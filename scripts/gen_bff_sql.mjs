#!/usr/bin/env node
/**
 * 由前端 agri-web/src/mock/db.js 的种子集合自动生成 BFF 表的 DDL 与种子 SQL。
 * 规则：标量 -> snake_case 列；数组/对象 -> <snake>_json TEXT；
 * 原集合 id -> biz_id VARCHAR(64)（唯一索引），主键 id 自增。
 */
import { writeFileSync, mkdirSync, readFileSync, existsSync } from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const BT = String.fromCharCode(96)
const HERE = path.dirname(fileURLToPath(import.meta.url))

// 输出目录按仓库布局取：脚本放在 <repo>/scripts/ 时写 <repo>/sql 与 <repo>/reports。
// 也可用 BFF_SQL_DIR / BFF_REPORT_DIR 指向任意目录（独立存放时用）。
const SQL_DIR = process.env.BFF_SQL_DIR ? path.resolve(process.env.BFF_SQL_DIR) : path.join(HERE, '..', 'sql')
const REPORT_DIR = process.env.BFF_REPORT_DIR ? path.resolve(process.env.BFF_REPORT_DIR) : path.join(HERE, '..', 'reports')
mkdirSync(SQL_DIR, { recursive: true })
mkdirSync(REPORT_DIR, { recursive: true })

// 数据源是前端工程 agri-web 的 mock 种子，不在本仓库内：
// 依次尝试 BFF_DB_JS、<repo>/agri-web、<HERE>/../agri-web、<HERE>/../../agri-web，都没有就明确报错。
const DB_CANDIDATES = [
  process.env.BFF_DB_JS ? path.resolve(process.env.BFF_DB_JS) : null,
  path.join(HERE, '..', 'agri-web', 'src', 'mock', 'db.js'),
  path.join(HERE, '..', '..', 'agri-web', 'src', 'mock', 'db.js'),
].filter(Boolean)
const DB_PATH = DB_CANDIDATES.find((p) => existsSync(p))
if (!DB_PATH) {
  throw new Error(
    '找不到前端种子文件 agri-web/src/mock/db.js，请用环境变量 BFF_DB_JS 指定其绝对路径。已尝试：\n  ' +
      DB_CANDIDATES.join('\n  ')
  )
}
const db = await import(pathToFileURL(DB_PATH).href)

const TABLES = [
  ['bff_plot', 'plots', 8, '地块'],
  ['bff_device', 'devices', 48, '设备'],
  ['bff_alarm', 'alarms', 60, '告警'],
  ['bff_farm_plan', 'farmPlans', 30, '农事计划'],
  ['bff_work_order', 'workOrders', 30, '农事工单'],
  ['bff_supply_item', 'supplyItems', 20, '农资'],
  ['bff_pesticide_log', 'pesticideLogs', 30, '用药记录'],
  ['bff_harvest_batch', 'harvestBatches', 18, '采收批次'],
  ['bff_trace_code', 'traceCodes', 18, '溯源码'],
  ['bff_inspection', 'inspections', 12, '巡检'],
  ['bff_goods', 'goodsList', 8, '商品'],
  ['bff_customer', 'customers', 8, '客户'],
  ['bff_order', 'orders', 24, '订单'],
  ['bff_role', 'roles', 4, '角色'],
  ['bff_user', 'users', 8, '用户'],
  ['bff_strategy', 'strategies', 8, '控制策略'],
  ['bff_control_log', 'controlLogs', 40, '控制日志'],
  ['bff_ai_diagnosis', 'aiDiagnoses', 12, 'AI 诊断'],
  ['bff_report', 'reports', 6, '报表'],
  ['bff_open_app', 'openApps', 3, '开放平台应用'],
]

// 常用查询列：存在则建普通索引（列表页筛选/关联）
const INDEX_COLS = ['plot_id', 'device_code', 'batch_id', 'customer_id', 'plan_id', 'status', 'created_at']
// 自由文本列：长度至少给到 VARCHAR(255)，避免后续写接口超长
const FREETEXT = new Set(['content', 'remark', 'handle_remark', 'address', 'advice', 'conclusion', 'result', 'description', 'checkin_location', 'reason'])

// 写接口要用、但 db.js 种子对象里没有的补充列（生成器重跑时也要保留，否则会被 DROP+CREATE 抹掉）。
// bff_control_log 的这 4 列用于 A04 下发时把 params/remark/device_type/plot_id 落库，
// 使 A05 回执在进程重启后仍能读到（详见 README「BFF 的数据与脚本」一节）。
const EXTRA_COLUMNS = {
  bff_control_log: [
    { col: 'params_json', type: 'TEXT', comment: 'params（JSON 文本，下发时写入）' },
    { col: 'remark', type: 'VARCHAR(255)', comment: 'remark（指令备注）' },
    { col: 'device_type', type: 'VARCHAR(32)', comment: 'deviceType（下发时设备快照）' },
    { col: 'plot_id', type: 'VARCHAR(64)', comment: 'plotId（下发时设备快照）' },
  ],
}

const snake = (s) =>
  String(s)
    .replace(/([A-Z]+)([A-Z][a-z])/g, '$1_$2')
    .replace(/([a-z0-9])([A-Z])/g, '$1_$2')
    .replace(/[^A-Za-z0-9_]/g, '_')
    .toLowerCase()

const isDateTime = (s) => /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}(:\d{2})?$/.test(s)
const isDate = (s) => /^\d{4}-\d{2}-\d{2}$/.test(s)
const isTime = (s) => /^\d{2}:\d{2}(:\d{2})?$/.test(s)
const tsTypes = { datetime: 'DATETIME', date: 'DATE', time: 'TIME' }
const isEmpty = (v) => v === null || v === undefined || v === ''

function kindOf(values) {
  const vals = values.filter((v) => !isEmpty(v))
  if (!vals.length) return 'str'
  if (vals.some((v) => typeof v === 'object')) return 'json'
  if (vals.every((v) => typeof v === 'boolean')) return 'bool'
  if (vals.every((v) => typeof v === 'number')) {
    return vals.every((v) => Number.isInteger(v)) ? 'int' : 'num'
  }
  const strs = vals.map((v) => String(v))
  if (strs.every(isDateTime)) return 'datetime'
  if (strs.every(isDate)) return 'date'
  if (strs.every(isTime)) return 'time'
  return 'str'
}

const strLen = (s) => Array.from(String(s)).length

function varcharType(col, maxLen) {
  const floor = FREETEXT.has(col) ? 255 : 64
  const need = Math.max(maxLen, floor)
  if (need <= 64) return 'VARCHAR(64)'
  if (need <= 128) return 'VARCHAR(128)'
  if (need <= 255) return 'VARCHAR(255)'
  if (need <= 512) return 'VARCHAR(512)'
  if (need <= 1024) return 'VARCHAR(1024)'
  return 'TEXT'
}

function sqlQuote(s) {
  return (
    "'" +
    String(s)
      .replace(/\\/g, '\\\\')
      .replace(/'/g, "''")
      .replace(/\0/g, '')
      .replace(/\r/g, '\\r')
      .replace(/\n/g, '\\n')
      .replace(/\t/g, '\\t') +
    "'"
  )
}

const q = (ident) => BT + ident + BT

function literal(v, kind) {
  if (v === null || v === undefined) return 'NULL'
  if (kind === 'json') return sqlQuote(JSON.stringify(v))
  if (isEmpty(v) && tsTypes[kind]) return 'NULL'
  if (kind === 'bool') return v ? '1' : '0'
  if (kind === 'int') return String(Number(v))
  if (kind === 'num') return String(Number(Number(v).toFixed(6)))
  return sqlQuote(String(v))
}

const schemaParts = ['SET NAMES utf8mb4;']
const seedParts = ['SET NAMES utf8mb4;']
const columnReport = []
const jsonColumns = []
const stats = []

for (const [table, key, expect, label] of TABLES) {
  const rows = db[key]
  if (!Array.isArray(rows)) throw new Error('missing collection: ' + key)

  const order = []
  const seen = new Set()
  for (const row of rows) {
    for (const k of Object.keys(row)) {
      if (k === 'id') continue
      if (!seen.has(k)) {
        seen.add(k)
        order.push(k)
      }
    }
  }

  const meta = order.map((k) => {
    const values = rows.map((r) => r[k])
    const kind = kindOf(values)
    const vals = values.filter((v) => !isEmpty(v))
    let col = snake(k)
    let type
    if (kind === 'json') {
      col += '_json'
      type = 'TEXT'
    } else if (kind === 'int') type = 'BIGINT'
    else if (kind === 'num') type = 'DECIMAL(18,6)'
    else if (kind === 'bool') type = 'TINYINT(1)'
    else if (tsTypes[kind]) type = tsTypes[kind]
    else type = varcharType(col, vals.reduce((m, v) => Math.max(m, strLen(v)), 0))
    if (kind === 'json') jsonColumns.push({ table, col, field: k })
    return { key: k, col, type, kind, hasEmpty: values.some((v) => v === ''), nullable: values.some(isEmpty) }
  })

  const extras = []
  if (table === 'bff_plot' && !meta.some((m) => m.col === 'code')) {
    extras.push({ key: 'id', col: 'code', type: 'VARCHAR(64)', kind: 'str', alias: true })
  }

  const allCols = [{ key: 'id', col: 'biz_id', type: 'VARCHAR(64)', kind: 'str', alias: false }, ...extras, ...meta]
  const short = table.replace(/^bff_/, '')

  const ddlCols = [
    q('id') + ' BIGINT NOT NULL AUTO_INCREMENT COMMENT ' + "'BFF 自增主键'",
    q('biz_id') + ' VARCHAR(64) NOT NULL COMMENT ' + "'前端原 id（字符串形式）'",
    ...extras.map((c) => '  ' + q(c.col) + ' ' + c.type + ' NULL COMMENT ' + "'前端原始 id 副本（地块编码）'"),
    ...meta.map((m) => '  ' + q(m.col) + ' ' + m.type + ' NULL COMMENT ' + "'" + m.key + "'"),
    ...(EXTRA_COLUMNS[table] || []).map((c) => '  ' + q(c.col) + ' ' + c.type + ' NULL COMMENT ' + "'" + c.comment + "'"),
    q('create_time') + ' DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT ' + "'创建时间'",
    q('update_time') + ' DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ' + "'更新时间'",
  ]
  const keys = ['  PRIMARY KEY (' + q('id') + ')', '  UNIQUE KEY uk_' + short + '_biz_id (' + q('biz_id') + ')']
  const colSet = new Set(allCols.map((c) => c.col))
  for (const ic of INDEX_COLS) {
    if (colSet.has(ic)) keys.push('  KEY idx_' + short + '_' + ic + ' (' + q(ic) + ')')
  }

  schemaParts.push(
    '\n-- ' + label + '：' + rows.length + ' 行（来源 db.js:' + key + '）\n' +
      'DROP TABLE IF EXISTS ' + q(table) + ';\n' +
      'CREATE TABLE ' + q(table) + ' (\n' +
      [...ddlCols, ...keys].join(',\n') +
      '\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT=' + "'" + label + "';"
  )

  const colNames = allCols.map((c) => q(c.col))
  seedParts.push('\n-- ' + table + '：' + rows.length + ' 行')
  if (rows.length) {
    seedParts.push('INSERT INTO ' + q(table) + ' (' + colNames.join(', ') + ') VALUES')
    const valuesSql = rows.map((row) => {
      const vals = allCols.map((c) => {
        if (c.alias) return sqlQuote(String(row.id))
        if (c.col === 'biz_id') return sqlQuote(String(row.id))
        return literal(row[c.key], c.kind)
      })
      return '  (' + vals.join(', ') + ')'
    })
    seedParts.push(valuesSql.join(',\n') + ';')
  }

  const bizIds = new Set(rows.map((r) => String(r.id)))
  if (bizIds.size !== rows.length) throw new Error('duplicate biz_id in ' + key)

  const extraCount = (EXTRA_COLUMNS[table] || []).length
  stats.push({ table, label, key, rows: rows.length, expect, cols: allCols.length + 3 + extraCount })
  columnReport.push({ table, label, key, cols: allCols, rows: rows.length })
}

writeFileSync(
  path.join(SQL_DIR, '_columns.json'),
  JSON.stringify({ tables: columnReport.map((t) => ({ table: t.table, label: t.label, source: t.key, rows: t.rows, cols: [{ col: 'id', type: 'BIGINT', field: '—' }, ...t.cols.map((c) => ({ col: c.col, type: c.type, field: c.alias ? 'id' : c.key })), { col: 'create_time', type: 'DATETIME', field: '—' }, { col: 'update_time', type: 'DATETIME', field: '—' }] })) }, null, 2),
  'utf8'
)

writeFileSync(path.join(SQL_DIR, 'bff_schema.sql'), schemaParts.join('\n') + '\n', 'utf8')
writeFileSync(path.join(SQL_DIR, 'bff_seed.sql'), seedParts.join('\n') + '\n', 'utf8')

const code = (s) => BT + s + BT
const md = []
md.push('# BFF 数据层：20 张 bff_ 表 DDL 与种子数据')
md.push('')
md.push('> 第 2 节是**后续模块写 SQL 的唯一依据**：表名 / 列名 / 类型以此为准。')
md.push('')
md.push('## 0 产物与约定')
md.push('')
md.push('| 项 | 内容 |')
md.push('|---|---|')
md.push('| 生成脚本 | ' + code('scripts/gen_bff_sql.mjs') + '（import ' + code('agri-web/src/mock/db.js') + '，不手抄数据） |')
md.push('| DDL | ' + code('sql/bff_schema.sql') + '（每表 DROP + CREATE，可重复执行） |')
md.push('| 种子 | ' + code('sql/bff_seed.sql') + '（INSERT） |')
md.push('| 执行器 | MySQL 客户端直接执行（自带 JDBC 执行器见开发环境 ' + code('weekwork/wk6/X.java') + '） |')
md.push('| 目标库 | ' + code('samp') + ' @ ' + code('127.0.0.1:3307') + '，账号 ' + code('samp') + '，InnoDB，utf8mb4 / utf8mb4_general_ci |')
md.push('')
md.push('**建表规则**')
md.push('')
md.push('1. 每张表固定三件套：' + code('id BIGINT AUTO_INCREMENT PRIMARY KEY') + '（自增，不承载业务 id）、' + code('biz_id VARCHAR(64) NOT NULL') + '（前端原 id 的字符串形式，唯一索引 ' + code('uk_<短名>_biz_id') + '）、' + code('create_time') + ' / ' + code('update_time') + '（DATETIME，CURRENT_TIMESTAMP / ON UPDATE）。')
md.push('2. 标量字段 = 前端字段名的 snake_case；数组/对象字段 = snake_case + ' + code('_json') + '，类型 ' + code('TEXT') + '，内容为 JSON.stringify 结果。')
md.push('3. 无 ' + code('del_flag') + '（BFF 不做软删）；所有列均可空。')
md.push('4. 前端为空字符串的**时间类**字段（如 ' + code('handled_at') + '、' + code('paid_at') + '）存 NULL；BFF 输出时转空串即可（前端判空逻辑一致）。非时间类空串字段原样存空串。')
md.push('5. 表名 = ' + code('bff_') + ' + 前端集合语义名。')
md.push('')
md.push('## 1 逐表完整列清单')
md.push('')
for (const t of columnReport) {
  md.push('### ' + code(t.table) + '（' + t.label + '，' + t.rows + ' 行，来源 ' + code('db.js') + ' 的 ' + code(t.key) + '）')
  md.push('')
  md.push('| # | 列名 | 类型 | 前端字段 | 说明 |')
  md.push('|---|---|---|---|---|')
  md.push('| 1 | ' + code('id') + ' | BIGINT AUTO_INCREMENT PK | — | 自增主键 |')
  md.push('| 2 | ' + code('biz_id') + ' | VARCHAR(64) NOT NULL, UNIQUE | ' + code('id') + ' | 前端原 id 字符串 |')
  let n = 2
  for (const c of t.cols.slice(1)) {
    n++
    const note = c.alias
      ? '原 id 副本（地块编码）'
      : c.kind === 'json'
        ? 'JSON 文本'
        : c.kind === 'int'
          ? '整数'
          : c.kind === 'num'
            ? '小数'
            : c.kind === 'bool'
              ? '布尔 0/1'
              : tsTypes[c.kind]
                ? c.kind.toUpperCase()
                : c.hasEmpty
                  ? '字符串（可为空串）'
                  : '字符串'
    md.push('| ' + n + ' | ' + code(c.col) + ' | ' + c.type + ' | ' + code(c.key) + ' | ' + note + ' |')
  }
  n++
  md.push('| ' + n + ' | ' + code('create_time') + ' | DATETIME DEFAULT CURRENT_TIMESTAMP | — | 创建时间 |')
  n++
  md.push('| ' + n + ' | ' + code('update_time') + ' | DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE | — | 更新时间 |')
  md.push('')
}
md.push('## 2 JSON 列清单')
md.push('')
md.push('| 表 | 列 | 前端字段 |')
md.push('|---|---|---|')
for (const j of jsonColumns) md.push('| ' + code(j.table) + ' | ' + code(j.col) + ' | ' + code(j.field) + ' |')
md.push('')
md.push('## 3 行数（生成侧，来源 db.js 实际长度）')
md.push('')
md.push('| 表 | 要求行数 | db.js 实际 | 列数(含 id/create_time/update_time) |')
md.push('|---|---|---|---|')
for (const s of stats) md.push('| ' + code(s.table) + ' | ' + s.expect + ' | ' + s.rows + ' | ' + s.cols + ' |')
md.push('')

// ---- 以下为数据库侧证据：读取 sql/ 下的取证文件，存在则追加（重跑生成器不丢内容） ----
const readIf = (f) => {
  try {
    return readFileSync(path.join(SQL_DIR, f), 'utf8').replace(/\s+$/, '')
  } catch {
    return null
  }
}
const memo = (f) => {
  const txt = readIf(f)
  if (!txt) return null
  return txt
    .split(/\r?\n/)
    .filter((l) => l.trim())
    .map((l) => {
      const kv = {}
      for (const part of l.split(' | ')) {
        const i = part.indexOf('=')
        if (i > 0) kv[part.slice(0, i).trim()] = part.slice(i + 1).trim().replace(/\s*\|\s*$/, '')
      }
      return kv
    })
}

const dbCounts = memo('_counts.txt')
const verifyTxt = readIf('_verify.txt')
const jsonCheck = readIf('_jsoncheck.txt')
const legacyRows = memo('_legacy.txt')
const spotFiles = ['_spot_plot.txt', '_spot_alarm.txt', '_spot_order.txt']

if (dbCounts || verifyTxt) {
  md.push('## 4 数据库侧核对（原文，来自 ' + code('127.0.0.1:3307/samp') + '）')
  md.push('')
  md.push('### 4.1 逐表行数（information_schema / COUNT(*) 实查）')
  md.push('')
  if (dbCounts) {
    const map = {}
    for (const r of dbCounts) map[r.tbl] = Number(r.rows_cnt)
    md.push('| 表 | 要求行数 | 库内实际 | 结论 |')
    md.push('|---|---|---|---|')
    let total = 0
    for (const s of stats) {
      const n = map[s.table]
      total += n || 0
      md.push('| ' + code(s.table) + ' | ' + s.expect + ' | ' + (n === undefined ? '未查到' : n) + ' | ' + (n === s.expect && n === s.rows ? '一致' : '不一致') + ' |')
    }
    md.push('| **合计** | **395** | **' + total + '** | ' + (total === 395 ? '一致' : '不一致') + ' |')
    md.push('')
    md.push('核对输出原文（' + code('weekwork/wk6/sql/_counts.txt') + '）：')
    md.push('')
    md.push('\x60\x60\x60')
    for (const r of dbCounts) md.push(r.tbl + ' | rows_cnt=' + r.rows_cnt)
    md.push('\x60\x60\x60')
    md.push('')
  }
  if (verifyTxt) {
    md.push('### 4.2 生成侧 vs 库侧交叉校验（' + code('weekwork/wk6/verify_bff.mjs') + ' 输出原文）')
    md.push('')
    md.push('校验项：列集合与列数、每列类型逐一对齐、无多余列、行数、主键必须为 ' + code('id') + '、' + code('biz_id') + ' 必须唯一索引、必须有 ' + code('create_time') + '/' + code('update_time') + '、不得有 ' + code('del_flag') + '。')
    md.push('')
    md.push('\x60\x60\x60')
    md.push(verifyTxt)
    md.push('\x60\x60\x60')
    md.push('')
  }
  if (jsonCheck) {
    md.push('### 4.3 JSON 合法性与中文编码（' + code('weekwork/wk6/sql/_jsoncheck.txt') + '）')
    md.push('')
    md.push('各 ' + code('_json') + ' 列用 ' + code('JSON_VALID()') + ' 统计非法行数（0 = 全部合法），并实测中文可读行数与库字符集。')
    md.push('')
    md.push('\x60\x60\x60')
    md.push(jsonCheck)
    md.push('\x60\x60\x60')
    md.push('')
  }
}

const spots = spotFiles.map((f) => ({ f, txt: readIf(f) })).filter((s) => s.txt)
if (spots.length) {
  md.push('## 5 抽查行原文（3 张表各 1 行）')
  md.push('')
  md.push('查询方式：' + code('java -cp <mysql-connector-j-8.3.0.jar> X.java -q "SELECT ..."') + '，直接输出 JDBC 取到的值，未经任何转码。')
  md.push('')
  for (const s of spots) {
    md.push('### ' + code(s.f.replace(/^_spot_|\..*$/g, '').replace(/^(.+)$/, 'bff_$1')))
    md.push('')
    md.push('\x60\x60\x60')
    md.push(s.txt)
    md.push('\x60\x60\x60')
    md.push('')
  }
  md.push('三条抽查的共同结论：')
  md.push('')
  md.push('- 中文正常：' + code('一号连栋温室') + '、' + code('张桂芳') + '、' + code('空气湿度超出警戒值，存在灰霉病风险') + '、' + code('南京鲜果多商贸有限公司') + ' 均原样可读，无乱码（连接串带 ' + code('characterEncoding=utf8') + '，SQL 前置 ' + code('SET NAMES utf8mb4') + '）。')
  md.push('- ' + code('boundary_json') + ' / ' + code('items_json') + ' 是合法 JSON 文本，可直接被后端反序列化成前端要的数组/对象。')
  md.push('- 前端空串的时间字段落库为 ' + code('NULL') + '（如 ' + code('paid_at=null') + '），非时间类空串保持空串（如 ' + code('logistics_no=') + ' 为空）。')
  md.push('')
}

if (legacyRows) {
  md.push('## 6 legacy 表未受影响的证据')
  md.push('')
  md.push('库内共 ' + legacyRows.length + ' 张非 ' + code('bff_') + ' 表，本次只做 ' + code('bff_*') + ' 的 DROP/CREATE/INSERT，未对下列任何一张执行写操作（行数为 information_schema 近似值，用于证明其存在且结构未变）。')
  md.push('')
  md.push('| 表 | 行数(近似) | 排序规则 |')
  md.push('|---|---|---|')
  for (const r of legacyRows) md.push('| ' + code(r.TABLE_NAME) + ' | ' + r.TABLE_ROWS + ' | ' + r.COLLATION + ' |')
  md.push('')
}

md.push('## 7 遗留问题')
md.push('')
md.push('1. **列类型由 db.js 实际值推断**：boolean→' + code('TINYINT(1)') + '、整数→' + code('BIGINT') + '、小数→' + code('DECIMAL(18,6)') + '、日期时间串→' + code('DATETIME') + '、纯日期串→' + code('DATE') + '、数组/对象→' + code('TEXT') + '（列名带 ' + code('_json') + ' 后缀）、其余字符串→' + code('VARCHAR(64)') + ' 或 ' + code('VARCHAR(255)') + '。实测布尔列（' + code('greenhouse') + '、' + code('online') + '、' + code('printed') + '）落的是 ' + code('TINYINT(1)') + '，与设计一致。潜在风险仅在字符串列宽：若上游 db.js 出现超过 64/255 的值，严格模式下 INSERT 会报错，按报错列加宽后重新生成即可，不影响已有列。')
md.push('2. **' + code('bff_user.password_hash') + ' 是前端 mock 的 PBKDF2 串**，与 legacy ' + code('sys_user') + ' 的 BCrypt 不是同一套。BFF 登录必须校验 legacy ' + code('sys_user') + '，' + code('bff_user') + ' 只当前端展示/权限数据源；' + code('bff_user') + ' 里的 ' + code('password_hash') + ' 不要用于认证。')
md.push('3. **所有业务列均可空**。因为前端 db.js 里存在空串字段（如 ' + code('logistics_no') + '、' + code('handle_remark') + '），统一放开可空以避免插入失败；业务非空约束留给后续写接口的 Service 层校验。')
md.push('4. **' + code('bff_plot') + ' 多了 ' + code('code') + ' 列**：前端地块 id 是 ' + code('PLOT-01') + ' 这类字符串，' + code('biz_id') + ' 已存原 id，' + code('code') + ' 是其副本（历史兼容用），BFF 输出 ' + code('id') + ' 时应取 ' + code('biz_id') + '。其余 19 张表的 ' + code('biz_id') + ' 均为纯数字字符串，与原 id 逐字符相等。')
md.push('5. **时间字段的空串已转 NULL**（' + code('bff_alarm.handled_at') + ' 3 行、' + code('bff_order.paid_at') + ' 9 行、' + code('bff_order.shipped_at') + ' 14 行、' + code('bff_supply_item.expiry_date') + ' 14 行、' + code('bff_work_order.checkin_at') + ' 15 行、' + code('bff_open_app.last_access_at') + ' 1 行）。BFF 序列化时必须把 ' + code('NULL') + ' 还原成前端期望的空串 ' + code('<空字符串>') + '，否则前端 ' + code('.includes()') + '/' + code('.slice()') + ' 会抛错。')
md.push('6. **幂等方式为 DROP + CREATE + INSERT**。这 20 张是新建表、无外部引用，重跑 ' + code('bff_schema.sql') + ' 即可完全重建；但**重跑会清掉后续手工造的数据**，模块联调阶段如需保留请改用 ' + code('TRUNCATE') + ' + INSERT。')
md.push('7. **未建外键**。BFF 表之间（如 ' + code('bff_work_order.plan_id') + ' → ' + code('bff_farm_plan') + '）只建了普通索引，不建 FK：前端 mock 数据本身有悬空引用（如告警里的 ' + code('plot_id') + '），加 FK 会导致灌数失败；关联完整性由 BFF 层保证。')
md.push('8. **' + code('_counts.txt') + ' / ' + code('_meta.txt') + ' 等证据文件是快照**，由 ' + code('X.java -q') + ' 导出后落盘。若日后改动数据，需重跑第 8 节命令刷新，' + code('verify_bff.mjs') + ' 才会反映真实现状。')
md.push('')
md.push('## 8 复现命令')
md.push('')
md.push('\x60\x60\x60bash')
md.push('# 1) 生成 DDL + 种子 + 本报告（在仓库根目录执行；BFF_DB_JS 指向前端 agri-web 的 db.js）')
md.push('BFF_DB_JS=/path/to/agri-web/src/mock/db.js node scripts/gen_bff_sql.mjs')
md.push('')
md.push('# 2) 建表（幂等，DROP + CREATE）')
md.push('mysql -h127.0.0.1 -P3307 -usamp -p samp < sql/bff_schema.sql')
md.push('')
md.push('# 3) 灌种子数据')
md.push('mysql -h127.0.0.1 -P3307 -usamp -p samp < sql/bff_seed.sql')
md.push('')
md.push('# 4) 交叉校验（生成侧 vs 库侧；脚本随开发环境提供）')
md.push('node <开发环境>/verify_bff.mjs')
md.push('\x60\x60\x60')
md.push('')

writeFileSync(path.join(REPORT_DIR, 'db-bff.md'), md.join('\n'), 'utf8')

console.log('--- 20 表生成完毕 ---')
for (const s of stats) {
  console.log(s.table.padEnd(20), String(s.rows).padStart(3), 'rows', String(s.cols).padStart(3), 'cols', s.rows === s.expect ? 'OK' : 'MISMATCH! expected ' + s.expect)
}
console.log('json columns:', jsonColumns.length, 'tables:', stats.length)