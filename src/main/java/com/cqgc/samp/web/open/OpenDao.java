package com.cqgc.samp.web.open;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 开放平台数据访问层。appSecret 只在换取 token 时按明文比对，对外一律掩码。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class OpenDao {

    /** last_access_at 可为 NULL，SQL 里直接兜成空串（Rows 不做日期转换） */
    private static final String APP_COLS =
            "CAST(biz_id AS UNSIGNED) AS id, app_id, app_name, app_secret, status, status_name, "
          + "scopes_json, DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at, "
          + "COALESCE(DATE_FORMAT(last_access_at, '%Y-%m-%d %H:%i:%s'), '') AS last_access_at";

    private final JdbcTemplate jdbcTemplate;

    public List<Map<String, Object>> findApps(String keyword, String status, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = where(keyword, status, args);
        String sql = "SELECT " + APP_COLS + " FROM bff_open_app" + where
                + " ORDER BY id ASC LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    public long countApps(String keyword, String status) {
        List<Object> args = new ArrayList<>();
        String where = where(keyword, status, args);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COUNT(*) AS c FROM bff_open_app" + where, args.toArray());
        return rows.isEmpty() ? 0L : ((Number) rows.get(0).get("c")).longValue();
    }

    private String where(String keyword, String status, List<Object> args) {
        StringBuilder sb = new StringBuilder(" WHERE 1=1");
        if (keyword != null && !keyword.trim().isEmpty()) {
            sb.append(" AND (app_id LIKE ? OR app_name LIKE ? OR scopes_json LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (status != null && !status.trim().isEmpty()) {
            sb.append(" AND status = ?");
            args.add(status.trim().toUpperCase());
        }
        return sb.toString();
    }

    public Map<String, Object> findAppByAppId(String appId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + APP_COLS + " FROM bff_open_app WHERE app_id = ? ORDER BY id LIMIT 1", appId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long nextAppId() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COALESCE(MAX(id), 0) + 1 AS n FROM bff_open_app");
        return rows.isEmpty() ? 1L : ((Number) rows.get(0).get("n")).longValue();
    }

    public void insertApp(long id, String appId, String appName, String appSecret,
                          String scopesJson, String status, String statusName) {
        jdbcTemplate.update(
                "INSERT INTO bff_open_app (id, biz_id, app_id, app_name, app_secret, status, status_name, "
              + "scopes_json, created_at, last_access_at, create_time, update_time) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW(), NULL, NOW(), NOW())",
                id, String.valueOf(id), appId, appName, appSecret, status, statusName, scopesJson);
    }

    public void touchLastAccess(String appId) {
        jdbcTemplate.update("UPDATE bff_open_app SET last_access_at = NOW(), update_time = NOW() "
                + "WHERE app_id = ?", appId);
    }
}
