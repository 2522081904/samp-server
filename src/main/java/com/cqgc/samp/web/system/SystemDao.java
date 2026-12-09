package com.cqgc.samp.web.system;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 系统管理 DAO：{@code bff_user} / {@code bff_role}（前端契约数据）
 * 与 {@code sys_user} / {@code sys_user_role}（真实认证数据）两张皮。
 *
 * <p>为什么不只用一张：{@code /auth/me} 与登录都走 {@code FrontAuthService → AuthDao}，
 * 认证只认 {@code sys_user.password}（BCrypt），而界面上的昵称、角色名、plotIds、perms
 * 来自 {@code bff_user}。新增/改口令必须两边同时写，否则「建了用户但登录不了」。
 */
@Repository
@RequiredArgsConstructor
public class SystemDao {

    private static final String USER_COLUMNS =
            "id, username, name, phone, email, role_code, role_name, perms_json, plot_ids_json, "
                    + "status, status_name, last_login_at, created_at";

    private static final String ROLE_COLUMNS =
            "id, code, name, description, perms_json, data_scope, user_count, created_at";

    private final JdbcTemplate jdbcTemplate;

    // ================================================================ 用户（bff_user）

    public long countUsers(String keyword, String roleCode, String status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM bff_user WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendUserFilters(sql, args, keyword, roleCode, status);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listUsers(String keyword, String roleCode, String status,
                                               int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + USER_COLUMNS + " FROM bff_user WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendUserFilters(sql, args, keyword, roleCode, status);
        sql.append(" ORDER BY id ASC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    public Map<String, Object> findUserById(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + USER_COLUMNS + " FROM bff_user WHERE id = ? LIMIT 1", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> findUserByUsername(String username) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + USER_COLUMNS + " FROM bff_user WHERE username = ? LIMIT 1", username);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long maxUserId() {
        Long max = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(id), 0) FROM bff_user", Long.class);
        return max == null ? 0L : max;
    }

    public long insertUser(String bizId, String username, String name, String phone, String email,
                           String roleCode, String roleName, String permsJson, String plotIdsJson,
                           String passwordHashJson, String status, String statusName) {
        String sql = "INSERT INTO bff_user (biz_id, username, name, phone, email, role_code, role_name,"
                + " perms_json, plot_ids_json, password_hash_json, status, status_name,"
                + " last_login_at, created_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, NOW())";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, bizId);
            ps.setString(2, username);
            ps.setString(3, name);
            ps.setString(4, phone);
            ps.setString(5, email);
            ps.setString(6, roleCode);
            ps.setString(7, roleName);
            ps.setString(8, permsJson);
            ps.setString(9, plotIdsJson);
            ps.setString(10, passwordHashJson);
            ps.setString(11, status);
            ps.setString(12, statusName);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    /** 插入后按主键回填 biz_id（biz_id 必须等于前端可见的业务 id，不能直接用 max+1，删除过行会错位） */
    public void updateUserBizId(long id, String bizId) {
        jdbcTemplate.update("UPDATE bff_user SET biz_id = ? WHERE id = ?", bizId, id);
    }

    /** 插入后按主键回填 biz_id（角色同上） */
    public void updateRoleBizId(long id, String bizId) {
        jdbcTemplate.update("UPDATE bff_role SET biz_id = ? WHERE id = ?", bizId, id);
    }

    public void updateUserProfile(long id, String name, String phone, String email, String status,
                                  String statusName) {
        jdbcTemplate.update("UPDATE bff_user SET name = ?, phone = ?, email = ?, status = ?,"
                + " status_name = ? WHERE id = ?", name, phone, email, status, statusName, id);
    }

    public void updateUserRole(long id, String roleCode, String roleNamePayload, String roleName,
                               String permsJson) {
        jdbcTemplate.update("UPDATE bff_user SET role_code = ?, role_name = ?, perms_json = ? WHERE id = ?",
                roleCode, roleName, permsJson, id);
    }

    public void updateUserPlotIds(long id, String plotIdsJson) {
        jdbcTemplate.update("UPDATE bff_user SET plot_ids_json = ? WHERE id = ?", plotIdsJson, id);
    }

    public void updateUserPasswordHashJson(long id, String passwordHashJson) {
        jdbcTemplate.update("UPDATE bff_user SET password_hash_json = ? WHERE id = ?",
                passwordHashJson, id);
    }

    public void updateUserStatus(long id, String status, String statusName) {
        jdbcTemplate.update("UPDATE bff_user SET status = ?, status_name = ? WHERE id = ?",
                status, statusName, id);
    }

    public void syncUsersOfRole(String roleCode, String roleName, String permsJson) {
        jdbcTemplate.update("UPDATE bff_user SET role_name = ?, perms_json = ? WHERE role_code = ?",
                roleName, permsJson, roleCode);
    }

    private void appendUserFilters(StringBuilder sql, List<Object> args, String keyword,
                                   String roleCode, String status) {
        if (notBlank(roleCode)) {
            sql.append(" AND role_code = ?");
            args.add(roleCode.trim());
        }
        if (notBlank(status)) {
            sql.append(" AND status = ?");
            args.add(status.trim());
        }
        if (notBlank(keyword)) {
            String like = likePattern(keyword);
            sql.append(" AND (LOWER(username) LIKE ? OR LOWER(name) LIKE ? OR LOWER(phone) LIKE ?"
                    + " OR LOWER(role_name) LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
    }

    // ================================================================ 角色（bff_role）

    public long countRoles(String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM bff_role WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendRoleFilters(sql, args, keyword);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listRoles(String keyword, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + ROLE_COLUMNS + " FROM bff_role WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendRoleFilters(sql, args, keyword);
        sql.append(" ORDER BY id ASC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    public Map<String, Object> findRoleById(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + ROLE_COLUMNS + " FROM bff_role WHERE id = ? LIMIT 1", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> findRoleByCode(String code) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + ROLE_COLUMNS + " FROM bff_role WHERE code = ? LIMIT 1", code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long maxRoleId() {
        Long max = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(id), 0) FROM bff_role", Long.class);
        return max == null ? 0L : max;
    }

    public long insertRole(String bizId, String code, String name, String description,
                           String permsJson, String dataScope) {
        String sql = "INSERT INTO bff_role (biz_id, code, name, description, perms_json, data_scope,"
                + " user_count, created_at) VALUES (?, ?, ?, ?, ?, ?, 0, NOW())";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, bizId);
            ps.setString(2, code);
            ps.setString(3, name);
            ps.setString(4, description);
            ps.setString(5, permsJson);
            ps.setString(6, dataScope);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public void updateRole(long id, String name, String description, String dataScope, String permsJson) {
        jdbcTemplate.update("UPDATE bff_role SET name = ?, description = ?, data_scope = ?,"
                + " perms_json = ? WHERE id = ?", name, description, dataScope, permsJson, id);
    }

    private void appendRoleFilters(StringBuilder sql, List<Object> args, String keyword) {
        if (notBlank(keyword)) {
            String like = likePattern(keyword);
            sql.append(" AND (LOWER(code) LIKE ? OR LOWER(name) LIKE ? OR LOWER(description) LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
        }
    }

    // ================================================================ 认证表（sys_user）

    public Map<String, Object> findSysUserByUsername(String username) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, username, status FROM sys_user WHERE username = ? AND del_flag = 0"
                        + " ORDER BY id LIMIT 1", username);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Long findRoleIdByCode(String roleCode) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role WHERE role_code = ? AND del_flag = 0 ORDER BY id LIMIT 1", roleCode);
        return rows.isEmpty() ? null : toLong(rows.get(0).get("id"));
    }

    public long insertSysUser(long tenantId, String username, String password, String realName,
                              String phone, String email, int status) {
        String sql = "INSERT INTO sys_user (tenant_id, username, password, real_name, phone, email,"
                + " status, login_fail_count, create_time, update_time, del_flag)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, 0, NOW(), NOW(), 0)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, tenantId);
            ps.setString(2, username);
            ps.setString(3, password);
            ps.setString(4, realName);
            ps.setString(5, phone);
            ps.setString(6, email);
            ps.setInt(7, status);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public void updateSysUserStatus(long userId, int status) {
        jdbcTemplate.update("UPDATE sys_user SET status = ?, update_time = NOW() WHERE id = ?",
                status, userId);
    }

    public void updateSysUserPassword(long userId, String password) {
        jdbcTemplate.update("UPDATE sys_user SET password = ?, login_fail_count = 0, lock_until = NULL,"
                + " update_time = NOW() WHERE id = ?", password, userId);
    }

    public void upsertSysUserRole(long userId, long roleId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id FROM sys_user_role WHERE user_id = ? AND del_flag = 0 ORDER BY id", userId);
        if (rows.isEmpty()) {
            jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id, create_time, update_time,"
                    + " del_flag) VALUES (?, ?, NOW(), NOW(), 0)", userId, roleId);
            return;
        }
        jdbcTemplate.update("UPDATE sys_user_role SET role_id = ?, update_time = NOW() WHERE user_id = ?",
                roleId, userId);
    }

    public Long defaultTenantId() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id FROM sys_tenant WHERE tenant_code = 'T0001' AND del_flag = 0 LIMIT 1");
        if (!rows.isEmpty()) {
            return toLong(rows.get(0).get("id"));
        }
        rows = jdbcTemplate.queryForList("SELECT id FROM sys_tenant ORDER BY id LIMIT 1");
        return rows.isEmpty() ? null : toLong(rows.get(0).get("id"));
    }

    // ================================================================ 工具

    private static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static String likePattern(String keyword) {
        String escaped = keyword.trim().toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
