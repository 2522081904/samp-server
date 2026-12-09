package com.cqgc.samp.web.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 认证端点的数据访问。
 *
 * <p>只读/只写 {@code sys_user} 与（可选）{@code bff_user}：
 * 账号与密码以 legacy 的 {@code sys_user}（BCrypt）为准，{@code bff_user} 仅用于补齐
 * 前端契约里的展示字段（{@code plot_ids_json} 等），表不存在时静默降级。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AuthDao {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 按「账号 + 租户编码」查用户。列名保持 snake_case，由调用方按名取值。
     */
    public Map<String, Object> findUser(String username, String tenantCode) {
        String sql = "SELECT u.id, u.tenant_id, u.username, u.password, u.real_name, u.phone, u.email, "
                + "u.status, u.lock_until, u.last_login_at, u.create_time "
                + "FROM sys_user u WHERE u.username = ? AND u.del_flag = 0 "
                + "AND (u.tenant_id = (SELECT id FROM sys_tenant WHERE tenant_code = ? AND del_flag = 0) "
                + "     OR NOT EXISTS (SELECT 1 FROM sys_tenant WHERE tenant_code = ? AND del_flag = 0)) "
                + "ORDER BY u.id LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, username, tenantCode, tenantCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * 按主键复查用户（登录成功后刷新 last_login_at，重新读一次拿最新值）。
     */
    public Map<String, Object> findById(Long userId) {
        String sql = "SELECT u.id, u.tenant_id, u.username, u.password, u.real_name, u.phone, u.email, "
                + "u.status, u.lock_until, u.last_login_at, u.create_time "
                + "FROM sys_user u WHERE u.id = ? AND u.del_flag = 0";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 登录成功：刷新最后登录时间并清零失败计数/锁定（与 legacy 语义一致） */
    public void markLoginSuccess(Long userId) {
        jdbcTemplate.update("UPDATE sys_user SET login_fail_count = 0, lock_until = NULL, "
                + "last_login_at = NOW(), update_time = NOW() WHERE id = ?", userId);
    }

    /**
     * 登录失败计数 +1。
     *
     * <p>只记账、不锁定：legacy 的 {@code /api/v1/auth/login} 仍保留「连错 5 次锁 15 分钟」，
     * 而 BFF 是演示环境的联调入口，多个页面/脚本会同时用错误口令做负向验证，
     * 一旦锁号整个演示就登不进来了。这里保留失败次数供排查，不做 lock_until 写入。
     */
    public void increaseFailCount(Long userId) {
        jdbcTemplate.update("UPDATE sys_user SET login_fail_count = login_fail_count + 1, "
                + "update_time = NOW() WHERE id = ?", userId);
    }

    /** 改密：直接写 BCrypt 串 */
    public int updatePassword(Long userId, String encodedPassword) {
        return jdbcTemplate.update("UPDATE sys_user SET password = ?, update_time = NOW() WHERE id = ?",
                encodedPassword, userId);
    }

    /**
     * 用户的角色（BFF 只需要角色码与角色名，不需要菜单树）。
     *
     * <p>取法与 legacy 的 {@code SysAuthMapper.findRoleCodeByUserId} 一致：
     * {@code sys_role} 关联 {@code sys_user_role}，按角色主键升序取第一条。
     */
    public List<Map<String, Object>> findRolesOfUser(Long userId) {
        String sql = "SELECT r.role_code, r.role_name FROM sys_role r "
                + "JOIN sys_user_role ur ON ur.role_id = r.id "
                + "WHERE ur.user_id = ? AND r.del_flag = 0 AND ur.del_flag = 0 "
                + "ORDER BY r.id";
        return jdbcTemplate.queryForList(sql, userId);
    }

    /**
     * 前端契约的展示字段（plotIds 等）。{@code bff_user} 由数据库 agent 播种，
     * 缺失或不可读时返回 null，由调用方降级为空数组，不影响登录。
     */
    public Map<String, Object> findFrontProfile(String username) {
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT name, phone, email, role_name, status, plot_ids_json FROM bff_user "
                            + "WHERE username = ? ORDER BY id LIMIT 1", username);
            return rows.isEmpty() ? null : rows.get(0);
        } catch (DataAccessException e) {
            log.debug("bff_user 不可用，plotIds 降级为空数组：{}", e.getMessage());
            return null;
        }
    }
}
