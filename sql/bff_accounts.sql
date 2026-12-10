-- ============================================================================
-- bff_accounts.sql —— BFF 契约适配层「前端 UI 账号」补齐脚本
--
-- 用途：让前端 agri-web 登录页的 8 个演示账号（admin / ops01 / ops02 /
--       farmer01 / farmer02 / farmer03 / supervisor01 / supervisor02）都能用
--       文档里写明的口令登录 /api/bff/v1。
--
-- 与 sql/data.sql 的关系：**并存，不替换**。data.sql 是 legacy 的 9 账号
-- 基线（admin + 5 名组员 + farmer01/ops01/sup01），是 G02 已交付文档 T05 的
-- 依据，本脚本不改动它，只补齐 data.sql 里没有的 5 个 BFF 账号（ops02 /
-- farmer02 / farmer03 / supervisor01 / supervisor02），并把 ops01 的口令校正
-- 成与其余演示账号一致的口径。
--
-- 口令口径（与 web/system/SystemService.java:44-45 的种子常量一致）：
--   admin                    -> admin123
--   其余所有 UI 账号           -> Agri@2026
--
-- 认证口径：/api/bff/v1/auth/login 只校验 sys_user.password（BCrypt，见
-- web/auth/FrontAuthService.java:89）；bff_user.password_hash_json 仅作展示
-- 与审计，不参与鉴权。下面写入的 password 就是 BCrypt（强度 10）真实哈希。
--
-- 幂等：sys_user 走 uk_username(tenant_id, username) 的 ON DUPLICATE KEY
--       UPDATE；sys_user_role 走 uk_user_role(user_id, role_id)。可重复执行，
--       重复执行不会新增行、也不会改变登录结果。
--       注意 supervisor02 的 status 固定为 0（停用）、bff_user.status 也是
--       'DISABLED'，用于演示前端的「账号停用」分支；重复执行会把它重设为停用，
--       这是有意的基线口径，不要为了让它能登录改成 1。
--
-- 执行：mysql -h127.0.0.1 -P3307 -usamp -p samp < sql/bff_accounts.sql
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) sys_user：补齐 5 个 UI 账号 + 校正 ops01 口令（其余账号不受影响）
-- ---------------------------------------------------------------------------
INSERT INTO sys_user (tenant_id, username, password, real_name, phone, email, status, del_flag) VALUES
(1, 'ops01',       '$2a$10$O6YwdwISLNhPEr0/h/6LPOg3PeNhNdl9ZZVT0vxLv/Dc3Q72r35C2', '运维一号', '13800000008', 'ops01@cqgc.edu.cn',       1, 0),
(1, 'ops02',       '$2a$10$EuFWC2YRInJ.EFUD/I4zVeQL9zyFWLejER3v6W0797qMKvPow5SaC', '王建国',   '13800000003', 'ops02@agri-demo.cn',      1, 0),
(1, 'farmer02',    '$2a$10$wiJQLFc5/erBYi/5UJcj8e/OW23b/2pUiwSwfKGEOpmVRarWwlV9S', '刘志强',   '13800000005', 'farmer02@agri-demo.cn',   1, 0),
(1, 'farmer03',    '$2a$10$9ugP7WTMZ1vzFAyblHuGPOTsekeyPLIw8aSBFypbhjjSU970yLxJS', '陈秀兰',   '13800000006', 'farmer03@agri-demo.cn',   1, 0),
(1, 'supervisor01', '$2a$10$sfD2oSTUYgd8U566qQkvoOqATLV7R3b8fGMPcCHwY/DjGyaSI7zei', '赵敏',     '13800000007', 'supervisor01@agri-demo.cn', 1, 0),
(1, 'supervisor02', '$2a$10$77JM7etT2sJ17gHs5xQe8ef8gDZYhKYotxfN9s3mVB27N1CzJoPjC', '孙丽',    '13800000008', 'supervisor02@agri-demo.cn', 0, 0)
ON DUPLICATE KEY UPDATE
  password  = VALUES(password),
  real_name = VALUES(real_name),
  phone     = VALUES(phone),
  email     = VALUES(email),
  status    = VALUES(status),
  del_flag  = VALUES(del_flag);

-- ---------------------------------------------------------------------------
-- 2) sys_user_role：给上述账号挂上角色（不写死 user_id，按 username 关联；
--    角色 id 按 sys_role.role_code 反查，避免依赖具体 id 值）
--    ops01/ops02 -> OPS，farmer01/farmer02/farmer03 -> FARMER，
--    supervisor01/supervisor02 -> SUPERVISOR
-- ---------------------------------------------------------------------------
INSERT INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id
FROM (
    SELECT 'ops01'        AS username, 'OPS'        AS role_code
    UNION ALL SELECT 'ops02',        'OPS'
    UNION ALL SELECT 'farmer02',     'FARMER'
    UNION ALL SELECT 'farmer03',     'FARMER'
    UNION ALL SELECT 'supervisor01', 'SUPERVISOR'
    UNION ALL SELECT 'supervisor02', 'SUPERVISOR'
) map
JOIN sys_user u ON u.tenant_id = 1 AND u.username = map.username AND u.del_flag = 0
JOIN sys_role r ON r.role_code = map.role_code AND r.del_flag = 0
ON DUPLICATE KEY UPDATE del_flag = 0;
