package com.cqgc.samp.mapper;

import com.cqgc.samp.dto.UserVO;
import com.cqgc.samp.entity.SysUser;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户 Mapper。
 */
@Mapper
public interface SysUserMapper {

    @Select("SELECT * FROM sys_user WHERE username = #{username} AND del_flag = 0 "
            + "AND tenant_id = (SELECT id FROM sys_tenant WHERE tenant_code = #{tenantCode} AND del_flag = 0)")
    SysUser findByUsernameAndTenant(@Param("username") String username, @Param("tenantCode") String tenantCode);

    @Select("SELECT * FROM sys_user WHERE id = #{id} AND del_flag = 0")
    SysUser findById(@Param("id") Long id);

    @Select("SELECT COUNT(1) FROM sys_user WHERE username = #{username} AND tenant_id = #{tenantId} AND del_flag = 0")
    int countByUsername(@Param("username") String username, @Param("tenantId") Long tenantId);

    @Select("SELECT * FROM sys_user WHERE del_flag = 0 ORDER BY id LIMIT #{offset}, #{size}")
    List<SysUser> listPage(@Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(1) FROM sys_user WHERE del_flag = 0")
    long countAll();

    @Select("<script>SELECT u.id AS userId, u.username AS username, u.real_name AS realName, "
            + "u.phone AS phone, u.email AS email, u.status AS status, u.last_login_at AS lastLoginAt, "
            + "u.create_time AS createTime, r.role_code AS roleCode, r.role_name AS roleName "
            + "FROM sys_user u LEFT JOIN sys_user_role ur ON ur.user_id = u.id AND ur.del_flag = 0 "
            + "LEFT JOIN sys_role r ON r.id = ur.role_id AND r.del_flag = 0 "
            + "WHERE u.del_flag = 0 "
            + "<if test='roleCode != null and roleCode != \"\"'> AND r.role_code = #{roleCode}</if>"
            + "<if test='keyword != null and keyword != \"\"'> AND (u.username LIKE CONCAT('%', #{keyword}, '%') "
            + "OR u.real_name LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + " ORDER BY u.id LIMIT #{offset}, #{size}</script>")
    List<UserVO> listUserPage(@Param("roleCode") String roleCode,
                              @Param("keyword") String keyword,
                              @Param("offset") int offset,
                              @Param("size") int size);

    @Select("<script>SELECT COUNT(DISTINCT u.id) FROM sys_user u "
            + "LEFT JOIN sys_user_role ur ON ur.user_id = u.id AND ur.del_flag = 0 "
            + "LEFT JOIN sys_role r ON r.id = ur.role_id AND r.del_flag = 0 "
            + "WHERE u.del_flag = 0 "
            + "<if test='roleCode != null and roleCode != \"\"'> AND r.role_code = #{roleCode}</if>"
            + "<if test='keyword != null and keyword != \"\"'> AND (u.username LIKE CONCAT('%', #{keyword}, '%') "
            + "OR u.real_name LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + "</script>")
    long countUserPage(@Param("roleCode") String roleCode, @Param("keyword") String keyword);

    @Insert("INSERT INTO sys_user (tenant_id, username, password, real_name, phone, email, status, "
            + "login_fail_count, create_time, update_time, del_flag) VALUES (#{tenantId}, #{username}, "
            + "#{password}, #{realName}, #{phone}, #{email}, 1, 0, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SysUser user);

    @Update("UPDATE sys_user SET login_fail_count = login_fail_count + 1, update_time = NOW() WHERE id = #{id}")
    int increaseFailCount(@Param("id") Long id);

    @Update("UPDATE sys_user SET login_fail_count = 0, lock_until = NULL, last_login_at = NOW(), "
            + "update_time = NOW() WHERE id = #{id}")
    int markLoginSuccess(@Param("id") Long id);

    @Update("UPDATE sys_user SET lock_until = DATE_ADD(NOW(), INTERVAL #{minutes} MINUTE), "
            + "update_time = NOW() WHERE id = #{id}")
    int lockAccount(@Param("id") Long id, @Param("minutes") int minutes);

    @Update("UPDATE sys_user SET status = 0, del_flag = 1, update_time = NOW() WHERE id = #{id}")
    int logicDelete(@Param("id") Long id);
}
