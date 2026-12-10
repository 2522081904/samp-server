# samp-server

SAMP 智慧农业综合管理平台 · 后端工程。Spring Boot 3.2.5 + Java 17 + MyBatis + MySQL 8。

> 后端同时提供两套接口：`/api/v1`（业务接口）与 `/api/bff/v1`（前端契约适配层）。分工与差异见下文[契约适配层（/api/bff/v1）](#契约适配层apibffv1)。

## 一、运行前准备

### 1. 环境要求

| 项 | 版本 |
|---|---|
| JDK | 17 |
| Maven | 3.9+ |
| MySQL | 8.0（InnoDB / utf8mb4） |
| Node.js | 18+（仅用于 newman 跑接口自测，可选） |

### 2. 建库导数据

```bash
mysql -h127.0.0.1 -P3306 -uroot -p -e "CREATE DATABASE samp DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
mysql -h127.0.0.1 -P3306 -uroot -p samp < sql/schema.sql
mysql -h127.0.0.1 -P3306 -uroot -p samp < sql/data.sql
# BFF 的 20 张 bff_ 表（前端页面要用），见下文「3. BFF 的数据与脚本」
mysql -h127.0.0.1 -P3306 -uroot -p samp < sql/bff_schema.sql
mysql -h127.0.0.1 -P3306 -uroot -p samp < sql/bff_seed.sql
```

`schema.sql` 建 28 张表，`data.sql` 写初始数据（2 个租户、9 个账号、12 台设备、576 条遥测、6 块地块、4 条策略、5 条告警、3 个批次等）。

### 3. 配置凭据（不入库）

数据库口令与 JWT 密钥**不写在受版本控制的配置里**。`application.yml` 从环境变量读取：

| 环境变量 | 说明 | 示例 |
|---|---|---|
| `DB_HOST` | 数据库地址 | `127.0.0.1` |
| `DB_PORT` | 数据库端口 | `3306` |
| `DB_NAME` | 库名 | `samp` |
| `DB_USERNAME` | 账号 | `samp` |
| `DB_PASSWORD` | 口令 | `******` |
| `JWT_SECRET` | 签名密钥（base64，解出 ≥32 字节） | `******` |

本地开发可以直接创建 `src/main/resources/application-local.yml`（已被 `.gitignore` 排除），把上面的值写进去，默认 profile 就是 `local`：

```yaml
spring:
  datasource:
    username: samp
    password: <你的口令>

samp:
  jwt:
    secret: <你的 base64 密钥>
```

也可以在启动时用环境变量注入：

```bash
DB_PASSWORD='******' JWT_SECRET='******' java -jar target/samp-server-1.0.0.jar
```

生成一个合规的 JWT 密钥：

```bash
openssl rand -base64 48
```

### 4. 启动

```bash
mvn clean package -DskipTests
java -jar target/samp-server-1.0.0.jar
```

端口 8080，无 context-path（接口路径自带 `/api/v1`）。启动成功日志末尾会打印 `Started SampApplication in X seconds`。

## 二、接口

26 个契约接口中**已实现 25 个**（API-01 至 API-23、API-25、API-26）；**API-24 大屏总览按接口契约文档 T03 变更记录 CHG-04 标记为暂缓（后续迭代），本期不实现、不联调**，访问返回 `404 / 40401`。

统一约定：

- 响应体 `{ code, message, data }`，成功 `code = 200`
- 认证 `Authorization: Bearer <token>`，登录 / 公开溯源查询 / 开放接口不参与
- 分页请求 `current` / `size`（size 上限 100），响应 `{ records, total, current, size }`
- 时间 `yyyy-MM-dd HH:mm:ss`（东八区）
- 写操作带 `X-Request-Id` 做幂等，重复请求返回 `40901`（24 小时窗口）
- 逻辑删除，所有查询带 `del_flag = 0`

错误码：

| code | 含义 |
|---|---|
| 200 | 成功 |
| 40001 | 参数校验失败 |
| 40101 | 未登录 / 令牌过期 / 签名校验失败 |
| 40102 | 账号或密码错误 |
| 40301 | 无访问权限 |
| 40401 | 资源不存在 / 接口不存在 |
| 40901 | 重复提交 |
| 42301 | 安全锁开启 / 账号锁定 |
| 42901 | 请求过于频繁 |
| 50001 | 服务异常 |

## 契约适配层（/api/bff/v1）

前端 `agri-web` 有 33 个页面，页面要的数据形状与业务接口给的不一致（扁平字段、`code = 0`、`page/size` 分页）。逐页改前端成本太大，于是在后端加一层**契约适配层（BFF）**：包 `com.cqgc.samp.web`，前缀 `/api/bff/v1`，68 个端点，按页面需要直接返回数据。

它与 `/api/v1` 那套**并行共存**：legacy 的 13 个 controller、26 个端点和 28 张业务表**业务语义**一个字节都没动——`com.cqgc.samp.controller` 包内没有任何修改。整个改动中**唯一**落在 legacy 包内的文件是 `common/interceptor/AuthInterceptor.java`：只追加了 3 条 BFF 免登录白名单（`+12` 行、`0` 删除，见下文「四条语义差异」第 4 条），legacy 自己的鉴权分支一行未改。最终形态是**同一份 MySQL、同一个 8080 进程上同时跑着两套接口**：

```
agri-web（33 个页面） ──> /api/bff/v1 ──> Spring Boot :8080 ──> MySQL samp
newman / 接口契约文档 ──> /api/v1      ──> （同一个 :8080 进程、同一个库）
```

### 1. 两套前缀对照

| 项       | 业务接口 `/api/v1`                     | 契约适配层 `/api/bff/v1`             |
| -------- | -------------------------------------- | ------------------------------------ |
| 实现包   | `com.cqgc.samp.controller`             | `com.cqgc.samp.web`                  |
| 端点数   | 26 个（13 个 controller；API-24 暂缓） | 68 个                                |
| 服务对象 | 接口契约文档、newman 集合              | 前端 `agri-web` 的 33 个页面         |
| 数据落点 | 28 张业务表                            | 20 张 `bff_` 表，另 1 张由代码自动建 |

`web/` 是新增包；下文「三、工程结构」的目录树已补上 `web/` 一行，末尾按 legacy、`web/`、合计三组分别给出 java 文件数与行数。

### 2. 四条语义差异

这四条是联调时最容易踩的坑，两套接口故意不一致：

1. **成功码**：legacy 是 `code = 200`，BFF 是 `code = 0`。
2. **分页**：legacy 入参 `current` / `size`，响应 `records` / `total` / `current` / `size`；BFF 入参 `page` / `size`，响应 `page` / `size` / `total` / `list`。
3. **业务错误**：legacy 返回真实 HTTP 4xx / 5xx；BFF 一律返回 HTTP 200，错误码放在 `body.code`。原因是前端 `agri-web` 的 axios 拦截器只认 `body.code`，返真 4xx 会把响应体里的 `message` 丢掉，页面只剩一句「请求失败」。
4. **免登录白名单**：BFF 只有三个入口不参与 JWT 校验——`POST /api/bff/v1/auth/login`、`GET /api/bff/v1/trace/public/**`、`POST /api/bff/v1/open/token`。

所以断言不能混着跑：`docs/test/G02-SAMP-API.postman_collection.json` 覆盖的是 legacy 那 26 个端点（`code = 200`、`records/current/size`），把请求指到 BFF 会整片失败。

### 3. BFF 的数据与脚本

BFF 不复用业务表，数据落在 20 张 `bff_` 前缀的新表里，下表行数是种子数据的实际行数：

| 表                  | 行数 | 表                 | 行数 |
| ------------------- | ---- | ------------------ | ---- |
| `bff_plot`          | 8    | `bff_goods`        | 8    |
| `bff_device`        | 48   | `bff_customer`     | 8    |
| `bff_alarm`         | 60   | `bff_order`        | 24   |
| `bff_farm_plan`     | 30   | `bff_role`         | 4    |
| `bff_work_order`    | 30   | `bff_user`         | 8    |
| `bff_supply_item`   | 20   | `bff_strategy`     | 8    |
| `bff_pesticide_log` | 30   | `bff_control_log`  | 40   |
| `bff_harvest_batch` | 18   | `bff_ai_diagnosis` | 12   |
| `bff_trace_code`    | 18   | `bff_report`       | 6    |
| `bff_inspection`    | 12   | `bff_open_app`     | 3    |

以上合计 395 行。建表与种子：

- `sql/bff_schema.sql`：41 条 DROP+CREATE 语句，建上述 20 张表。
- `sql/bff_seed.sql`：21 条 INSERT，写上述种子数据。
- `sql/bff_accounts.sql`：3 条语句，把前端登录页要的 8 个演示账号在 legacy 的 `sys_user` / `sys_user_role` 里补齐——`ops02` / `farmer02` / `farmer03` / `supervisor01` / `supervisor02` 这 5 个在 `sql/data.sql` 的 9 条账号基线里并不存在，另把 `ops01` 的口令校正到同一口径。口令与 `SystemService` 的种子常量一致：`admin` 是 `admin123`，其余都是 `Agri@2026`；`password` 直接写 BCrypt 哈希，认证仍只读 `sys_user`（`bff_user` 只补展示字段）。它与 `sql/data.sql` **并存、不替换**后者，且可重复执行（`sys_user` 走 `uk_username`、`sys_user_role` 走 `uk_user_role` 的 `ON DUPLICATE KEY UPDATE`），重跑不新增行、也不改变登录结果；`supervisor02` 有意保持停用（`sys_user.status = 0` + `bff_user.status = 'DISABLED'`），用来演示前端的停用分支。
- `scripts/gen_bff_sql.mjs`：上面两份 SQL 的**生成器**（Node ESM，无第三方依赖）。它直接 `import` 前端工程的种子集合 `agri-web/src/mock/db.js`，按值的实际类型推列类型（boolean→`TINYINT(1)`、整数→`BIGINT`、小数→`DECIMAL(18,6)`、数组/对象→`*_json TEXT`、其余字符串→`VARCHAR(64/128/255/512/1024)` 或 `TEXT`），顺手写出 `sql/_columns.json` 与本表行数的自查。**不要手改上面两份 SQL**，改数据就重跑生成器。
- 生成器怎么跑：`BFF_DB_JS=<agri-web 绝对路径>/src/mock/db.js node scripts/gen_bff_sql.mjs`（把 `<agri-web 绝对路径>` 换成你本机前端工程的位置）。`BFF_DB_JS` 必填：种子数据在前端工程里，本仓库单独 clone 时同级与上级都没有 `agri-web/`，直接跑会报 `Error: 找不到前端种子文件 agri-web/src/mock/db.js，请用环境变量 BFF_DB_JS 指定其绝对路径。已尝试：<repo>/agri-web/src/mock/db.js 与 <repo>/../agri-web/src/mock/db.js`。可选 `BFF_SQL_DIR` / `BFF_REPORT_DIR` 改输出目录，默认写回 `sql/` 与 `reports/`。
- `bff_farm_record` 不在脚本里，由代码 `@PostConstruct` 执行 `CREATE TABLE IF NOT EXISTS` 自动建。
- `bff_control_log` 另有 4 列不在 `db.js` 种子里、由 A04 下发指令时写入：`params_json TEXT`（指令参数，JSON 文本）、`remark VARCHAR(255)`、`device_type VARCHAR(32)`、`plot_id VARCHAR(64)`（后两列是下发时设备快照）。因此 `sql/bff_schema.sql` 的这张表比生成器默认输出多 4 列；生成器里用 `EXTRA_COLUMNS` 白名单保持，重跑不会把它抹掉。种子数据这 4 列为 `NULL`，行数仍是 40。
- 原有 28 张业务表一行没改，legacy 的查询与断言不受影响。

### 4. 前端如何切到 BFF

只改 `agri-web/.env.development` 两行：

```bash
VITE_API_BASE_URL=/api/bff/v1
VITE_USE_MOCK=false
```

Vite 的 `/api` 代理原样转发到 8080（不改写路径），前端请求 `/api/bff/v1/...` 到后端仍是 `/api/bff/v1/...`。演示账号 `admin` / `admin123`，登录以 `sys_user` 为准，`bff_user` 只补展示字段（两个身份源）。

## 三、工程结构

```
src/main/java/com/cqgc/samp/
├── SampApplication.java        启动类
├── common/                     统一响应 Result<T>、错误码、分页 PageQuery/PageResult、
│   └── interceptor/            全局异常处理 GlobalExceptionHandler、
│                               JWT 拦截、幂等拦截、限流拦截
├── config/                     MyBatis、Web、属性绑定
├── controller/                 13 个（Auth/Device/Telemetry/Control/Plot/Farm/
│                               Supply/Trace/Alarm/Analysis/Order/User/OpenApi）
├── web/                        契约适配层（BFF）：13 个 controller、68 个端点，
│                              前缀 /api/bff/v1，按前端页面需要返回数据
├── service/ + service/impl/    13 + 13
├── mapper/                     14 个 MyBatis 接口
├── entity/                     28 个，与 28 张表一一对应
└── dto/                        38 个请求/响应对象
```

上表是 legacy 口径：137 个 java 文件，5,969 行。`web/`（BFF）是后加的独立包，61 个 java 文件、11,404 行，不计入这两个数；合计 198 个 java 文件、17,373 行。

`docs/deliverables/` 存放实训阶段评审的正式交付文档（T05/T06/T07/T10/T11，docx + pdf），说明见其中的 README。

## 四、接口自测

自测证据都在 `docs/test/`：

```bash
# 1. 启动服务后跑 Postman 集合（13 文件夹 / 44 请求 / 148 断言）
npx newman run docs/test/G02-SAMP-API.postman_collection.json \
  -e docs/test/G02-SAMP-API.postman_environment.json \
  -r cli,json --reporter-json-export docs/test/newman-report.json

# 2. 补充 curl 冒烟（40 用例，含 5 个异常场景）
bash docs/test/smoke.sh
```

最近一次结果：**Newman 44 请求 / 148 断言 / 0 失败**，`smoke.sh` **40 用例 / 40 通过 / 0 失败**。

复跑前建议重置库（API-16/23/25 有唯一键，第二轮会撞）：

```bash
mysql -h127.0.0.1 -P3306 -uroot -p -e "DROP DATABASE samp; CREATE DATABASE samp DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
mysql -h127.0.0.1 -P3306 -uroot -p samp < sql/schema.sql
mysql -h127.0.0.1 -P3306 -uroot -p samp < sql/data.sql
```

## 五、部署形态

本项目**以后端本地运行为准**，仓库里没有线上后端实例，也没有可用的公网地址。

| 形态 | 状态 | 说明 |
| ---- | ---- | ---- |
| 本地前后端联调 | **正式运行形态** | MySQL 3307 → Spring Boot 8080 → Vite 5173，接口走真实数据库 |
| 前端静态演示站 | 仅作预览 | `2522081904/SAMP-zhihuinongye` 的 GitHub Pages 站是 **mock 演示**，数据由浏览器端假数据提供，不连本仓库的后端 |

需要注意的两点：

- 静态演示站的登录只是前端路由门槛，改动浏览器本地存储即可绕过，**不能当作安全边界**；真实鉴权（JWT + 拦截器 + 按钮级权限）只在本地后端运行时生效。
- 因此评审时若要验证接口、权限、限流、幂等这些行为，必须在本地按上文「运行前准备」把后端和数据库跑起来，静态站上看到的交互不代表真实行为。

## 六、已知简化

以下是实现时做了简化的地方，如实记录：

1. **API-21 AI 病虫害识别**：5 条关键词规则匹配，非模型推理；`confidence` 为按命中数计算的伪置信度，`imageUrl` 只存不解析。
2. **API-22 报表导出**：缺省返回 JSON（`columns[]` + `rows[][]`），`format=csv` 返回带 BOM 的 CSV，不产出 xlsx。
3. **API-23 订单发货**：只把状态由 PAID 改为 SHIPPED 并写 `ship_at` / `express_no`，不调物流接口、不扣库存。
4. **API-14 农药安全间隔**：`safetyDays` 落库但不做校验，不阻断采收批次登记。
5. **API-12 工单打卡**：只做经纬度范围校验，不与地块边界做点在多边形判断。
6. **API-05 遥测入库**：不按阈值生成告警，`alr_alarm` 仅由种子数据提供。
7. **API-08 策略**：只持久化，无调度器评估阈值自动下发（全工程无 `@Scheduled`）。
8. **开放接口签名时间窗**：`samp.openapi.sign-window-seconds` 已声明但未在代码中使用，仅比对 HMAC 值。
9. **API-26 追溯上报**：只写回执表，不创建真实批次与检测记录。
10. **溯源码**：实测为 17 位（`AG` + 8 位日期 + 7 位序号），契约示例是 18 位。
11. **API-17 traceEvents**：由农事计划与农药记录拼装，非独立事件流表。
12. **限流**：单机内存计数，多实例不共享，重启清零。
13. **幂等覆盖**：仅 API-04 / 05 / 16 / 23 四个写接口，其余写接口无幂等保护。
