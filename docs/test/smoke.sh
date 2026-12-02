#!/usr/bin/env bash
# G02 SAMP 后端 curl 冒烟脚本
# 覆盖 API-01~API-23、API-25、API-26 共 25 个接口 + 异常场景（40001/40101/40102/40301/40401/40901/42301）
# 使用：bash docs/test/smoke.sh
# 输出：docs/test/smoke-result.txt（同时打印到控制台）
#
# 注：所有含中文的请求体一律走 --data-binary @<file>，
#     因为 bash 内联的中文参数会以 GBK 字节传给 curl，导致后端 Jackson 报 Invalid UTF-8。
set -u

BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/smoke-result.txt"
TPL="$HERE/payload"
TMP="$(mktemp -d)"
PASS=0
FAIL=0
CASE=0

: > "$OUT"

log() { echo "$*" | tee -a "$OUT"; }
hr()  { log "----------------------------------------------------------------------"; }

# check <用例名> <期望HTTP> <期望code> <实际HTTP> <响应体>
check() {
  local name="$1" exp_http="$2" exp_code="$3" act_http="$4" body="$5"
  CASE=$((CASE + 1))
  local act_code
  act_code=$(echo "$body" | grep -o '"code":[0-9]*' | head -1 | cut -d: -f2)
  local verdict="FAIL"
  if [ "$act_http" = "$exp_http" ] && [ "$act_code" = "$exp_code" ]; then
    verdict="PASS"; PASS=$((PASS + 1))
  else
    FAIL=$((FAIL + 1))
  fi
  log "[$verdict] #$(printf '%02d' "$CASE") $name"
  log "        expect HTTP=$exp_http code=$exp_code | actual HTTP=$act_http code=${act_code:-none}"
  log "        body: $(echo "$body" | head -c 300)"
}

# call <method> <path> <extra curl args...>  -> 设置 RESP_HTTP / RESP_BODY
call() {
  local method="$1" path="$2"; shift 2
  local f
  f=$(mktemp "$TMP/resp.XXXXXX")
  RESP_HTTP=$(curl -s -o "$f" -w '%{http_code}' -X "$method" "$BASE_URL$path" "$@")
  RESP_BODY=$(cat "$f")
  rm -f "$f"
}

# tpl <模板名> <输出名> <sed 表达式>...  生成临时请求体
tpl() {
  local src="$1" dst="$2"; shift 2
  local args=()
  local e
  for e in "$@"; do args+=(-e "$e"); done
  sed "${args[@]}" "$TPL/$src" > "$TMP/$dst"
}

log "G02 SAMP 后端冒烟测试   BASE_URL=$BASE_URL"
log "执行时间：$(date '+%Y-%m-%d %H:%M:%S')"
hr

AUTH=()
JSON=(-H "Content-Type: application/json")

# ---------------- 0. 登录拿 token ----------------
call POST "/api/v1/auth/login" "${JSON[@]}" --data-binary @"$TPL/login.json"
check "API-01 登录（admin/admin123）" 200 200 "$RESP_HTTP" "$RESP_BODY"
TOKEN=$(echo "$RESP_BODY" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
if [ -z "$TOKEN" ]; then
  log "!! 登录失败，后续用例无法执行，终止。"
  log "用例总数 = $CASE    通过 = $PASS    失败 = $FAIL"
  exit 1
fi
AUTH=(-H "Authorization: Bearer $TOKEN")
log "token 长度 = ${#TOKEN}"
hr

RUN_TAG=$(date +%H%M%S)
RUN_ID="smoke$(date +%s)"

# ---------------- 01 认证 ----------------
call GET "/api/v1/auth/profile" "${AUTH[@]}"
check "API-02 当前用户信息与权限树" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/auth/login" "${JSON[@]}" --data-binary @"$TPL/login-bad.json"
check "【异常】账号或密码错误 → HTTP400/40102" 400 40102 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/auth/login" "${JSON[@]}" --data-binary @"$TPL/login-empty.json"
check "【异常】参数校验失败 → HTTP400/40001" 400 40001 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/devices"
check "【异常】未登录 → HTTP401/40101" 401 40101 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 02 设备 ----------------
call GET "/api/v1/devices?current=1&size=5" "${AUTH[@]}"
check "API-03 设备列表（分页）" 200 200 "$RESP_HTTP" "$RESP_BODY"

# ---------------- 03 遥测 ----------------
call POST "/api/v1/telemetry/batch" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-tel" \
  --data-binary @"$TPL/telemetry.json"
check "API-05 遥测批量上报" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/telemetry/batch" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-tel" \
  --data-binary @"$TPL/telemetry.json"
check "【异常】重复 X-Request-Id → HTTP409/40901" 409 40901 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/telemetry/latest?plotId=1" "${AUTH[@]}"
check "API-06 最新遥测快照" 200 200 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/telemetry/history?deviceId=1&current=1&size=5" "${AUTH[@]}"
check "API-07 历史遥测（分页）" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 04 控制 ----------------
call POST "/api/v1/devices/9/commands" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-cmd" \
  --data-binary @"$TPL/command.json"
check "API-04 下发启停指令" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/devices/9/commands" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-cmd" \
  --data-binary @"$TPL/command.json"
check "【异常】指令重复提交 → HTTP409/40901" 409 40901 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/devices/11/commands" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-cmd2" \
  --data-binary @"$TPL/command-simple.json"
check "【异常】设备安全锁 → HTTP423/42301" 423 42301 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/auth/login" "${JSON[@]}" --data-binary @"$TPL/login-farmer.json"
FTOKEN=$(echo "$RESP_BODY" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
call POST "/api/v1/devices/9/commands" "${JSON[@]}" -H "Authorization: Bearer $FTOKEN" \
  -H "X-Request-Id: $RUN_ID-cmd3" --data-binary @"$TPL/command-simple.json"
check "【异常】无 iot:control 权限 → HTTP403/40301" 403 40301 "$RESP_HTTP" "$RESP_BODY"

tpl strategy.json strategy-gen.json "s/__RUN_TAG__/$RUN_TAG/"
call POST "/api/v1/strategies" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TMP/strategy-gen.json"
check "API-08 新增控制策略" 200 200 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/control/logs?current=1&size=5" "${AUTH[@]}"
check "API-09 控制日志（分页）" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 05 地块 ----------------
call GET "/api/v1/plots" "${AUTH[@]}"
check "API-10 地块列表" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 06 农事 ----------------
call POST "/api/v1/farm/plans" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TPL/plan.json"
check "API-11 创建农事计划" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/farm/orders/4/checkin" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TPL/checkin.json"
check "API-12 工单打卡" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 07 农资 ----------------
call POST "/api/v1/supplies/outbound" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TPL/outbound.json"
check "API-13 农资出库" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/pesticide/records" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TPL/pesticide.json"
check "API-14 农药使用登记" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 08 追溯 ----------------
call POST "/api/v1/harvest/batches" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TPL/batch.json"
check "API-15 采收批次登记" 200 200 "$RESP_HTTP" "$RESP_BODY"
NEW_BATCH_ID=$(echo "$RESP_BODY" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
NEW_BATCH_ID=${NEW_BATCH_ID:-3}
log "        新批次 ID = $NEW_BATCH_ID"

tpl codes.json codes-gen.json "s/__BATCH_ID__/$NEW_BATCH_ID/"
call POST "/api/v1/trace/codes" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-code" \
  --data-binary @"$TMP/codes-gen.json"
check "API-16 生成溯源码" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/trace/codes" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-code" \
  --data-binary @"$TMP/codes-gen.json"
check "【异常】溯源码重复生成 → HTTP409/40901" 409 40901 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/trace/AG202611010012301"
check "API-17 扫码溯源查询（匿名，无需 token）" 200 200 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/trace/AG000000000000000"
check "【异常】溯源码不存在 → HTTP400/40001" 400 40001 "$RESP_HTTP" "$RESP_BODY"

tpl inspect.json inspect-gen.json "s/__BATCH_ID__/$NEW_BATCH_ID/"
call POST "/api/v1/inspect/reports" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TMP/inspect-gen.json"
check "API-18 检测报告录入" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 09 告警 ----------------
call GET "/api/v1/alarms?current=1&size=5" "${AUTH[@]}"
check "API-19 告警列表（分页）" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/api/v1/alarms/3/handle" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TPL/handle.json"
check "API-20 告警处置" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 10 分析 ----------------
call POST "/api/v1/ai/diagnose" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TPL/diagnose.json"
check "API-21 病虫害识别" 200 200 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/reports/export?reportType=harvest" "${AUTH[@]}"
check "API-22 报表导出（JSON）" 200 200 "$RESP_HTTP" "$RESP_BODY"

call GET "/api/v1/reports/export?reportType=harvest&format=csv" "${AUTH[@]}"
CASE=$((CASE + 1))
if printf '%s' "$RESP_BODY" | grep -q '批次号,地块,作物'; then
  PASS=$((PASS + 1)); log "[PASS] #$(printf '%02d' $CASE) API-22 报表导出（CSV，中文表头 + BOM 应答）"
else
  FAIL=$((FAIL + 1)); log "[FAIL] #$(printf '%02d' $CASE) API-22 报表导出（CSV）"
fi
log "        body: $(printf '%s' "$RESP_BODY" | head -c 200)"
hr

# ---------------- 11 订单 ----------------
call PUT "/api/v1/orders/1/ship" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-ship" \
  --data-binary @"$TPL/ship.json"
check "API-23 订单发货" 200 200 "$RESP_HTTP" "$RESP_BODY"

call PUT "/api/v1/orders/1/ship" "${JSON[@]}" "${AUTH[@]}" -H "X-Request-Id: $RUN_ID-ship" \
  --data-binary @"$TPL/ship.json"
check "【异常】订单重复发货 → HTTP409/40901" 409 40901 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 12 用户 ----------------
call GET "/api/v1/users?current=1&size=5" "${AUTH[@]}"
check "API-25 用户列表（分页）" 200 200 "$RESP_HTTP" "$RESP_BODY"

tpl user.json user-gen.json "s/__USERNAME__/$RUN_ID/"
call POST "/api/v1/users" "${JSON[@]}" "${AUTH[@]}" --data-binary @"$TMP/user-gen.json"
check "API-25 新增用户" 200 200 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 13 开放接口（HMAC-SHA256 验签） ----------------
BATCH_NO="HC-PUSH-$RUN_ID"
tpl push.json push-gen.json "s/__BATCH_NO__/$BATCH_NO/"
SIGN=$(openssl dgst -sha256 -hmac 'SK20261201G02SAMP' -r "$TMP/push-gen.json" | cut -d' ' -f1)
log "        openapi body-md5-independent sign = $SIGN"

call POST "/openapi/v1/trace/push" "${JSON[@]}" -H "X-App-Key: AK20261201" -H "X-Sign: $SIGN" \
  --data-binary @"$TMP/push-gen.json"
check "API-26 追溯上报（HMAC-SHA256 验签）" 200 200 "$RESP_HTTP" "$RESP_BODY"

call POST "/openapi/v1/trace/push" "${JSON[@]}" -H "X-App-Key: AK20261201" -H "X-Sign: $SIGN" \
  --data-binary @"$TMP/push-gen.json"
check "【异常】同批次重复上报 → HTTP409/40901" 409 40901 "$RESP_HTTP" "$RESP_BODY"

call POST "/openapi/v1/trace/push" "${JSON[@]}" -H "X-App-Key: AK20261201" -H "X-Sign: deadbeef" \
  --data-binary @"$TMP/push-gen.json"
check "【异常】签名错误 → HTTP401/40101" 401 40101 "$RESP_HTTP" "$RESP_BODY"
hr

# ---------------- 14 兜底 ----------------
call GET "/api/v1/nosuchpath" "${AUTH[@]}"
check "【异常】接口不存在 → HTTP404/40401" 404 40401 "$RESP_HTTP" "$RESP_BODY"

hr
log "用例总数 = $CASE    通过 = $PASS    失败 = $FAIL"
if [ "$FAIL" -eq 0 ]; then
  log "结果：全部通过"
else
  log "结果：存在失败，请检查上方 FAIL 行"
fi
rm -rf "$TMP"
echo "报告已写入 $OUT"
[ "$FAIL" -eq 0 ]
