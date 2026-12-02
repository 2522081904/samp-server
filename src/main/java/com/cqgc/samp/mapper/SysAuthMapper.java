package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.SysOpenApp;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 角色 / 租户 / 开放应用 Mapper。
 */
@Mapper
public interface SysAuthMapper {

    @Select("SELECT r.role_code FROM sys_role r JOIN sys_user_role ur ON ur.role_id = r.id "
            + "WHERE ur.user_id = #{userId} AND r.del_flag = 0 AND ur.del_flag = 0 "
            + "ORDER BY r.id LIMIT 1")
    String findRoleCodeByUserId(@Param("userId") Long userId);

    @Select("SELECT r.role_code AS roleCode, r.role_name AS roleName FROM sys_role r "
            + "JOIN sys_user_role ur ON ur.role_id = r.id "
            + "WHERE ur.user_id = #{userId} AND r.del_flag = 0 AND ur.del_flag = 0 "
            + "ORDER BY r.id LIMIT 1")
    Map<String, Object> findRoleByUserId(@Param("userId") Long userId);

    @Select("SELECT role_code AS roleCode, role_name AS roleName FROM sys_role "
            + "WHERE role_code = #{roleCode} AND del_flag = 0")
    Map<String, Object> findRoleByCode(@Param("roleCode") String roleCode);

    @Select("SELECT t.tenant_code AS tenantCode, t.tenant_name AS tenantName FROM sys_tenant t "
            + "JOIN sys_user u ON u.tenant_id = t.id WHERE u.id = #{userId} AND t.del_flag = 0")
    Map<String, Object> findTenantByUserId(@Param("userId") Long userId);

    @Select("SELECT id FROM sys_tenant WHERE tenant_code = #{code} AND del_flag = 0")
    Long findTenantIdByCode(@Param("code") String code);

    @Select("SELECT * FROM sys_open_app WHERE app_key = #{appKey} AND del_flag = 0")
    SysOpenApp findOpenApp(@Param("appKey") String appKey);

    @Select("SELECT r.id FROM sys_role r WHERE r.role_code = #{roleCode} AND r.del_flag = 0")
    Long findRoleIdByCode(@Param("roleCode") String roleCode);

    @Insert("INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, del_flag) "
            + "VALUES (#{userId}, #{roleId}, NOW(), NOW(), 0)")
    int insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    @Select("SELECT ur.user_id AS userId, r.role_code AS roleCode, u.username AS username, "
            + "u.real_name AS realName FROM sys_user_role ur "
            + "JOIN sys_role r ON r.id = ur.role_id JOIN sys_user u ON u.id = ur.user_id "
            + "WHERE ur.user_id IN (SELECT id FROM sys_user WHERE del_flag = 0) AND ur.del_flag = 0")
    List<Map<String, Object>> listUserRoles();
}
