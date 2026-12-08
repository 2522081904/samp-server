# samp-server

SAMP 智慧农业综合管理平台 · 后端工程。Spring Boot 3.2.5 + Java 17 + MyBatis + MySQL 8。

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
├── service/ + service/impl/    13 + 13
├── mapper/                     14 个 MyBatis 接口
├── entity/                     28 个，与 28 张表一一对应
└── dto/                        38 个请求/响应对象
```

137 个 java 文件，5,957 行。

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
