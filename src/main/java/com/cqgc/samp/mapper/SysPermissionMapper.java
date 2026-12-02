package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限 Mapper。
 */
@Mapper
public interface SysPermissionMapper {

    @Select("SELECT DISTINCT p.perm_code FROM sys_permission p "
            + "JOIN sys_role_permission rp ON rp.perm_id = p.id AND rp.del_flag = 0 "
            + "JOIN sys_user_role ur ON ur.role_id = rp.role_id AND ur.del_flag = 0 "
            + "WHERE ur.user_id = #{userId} AND p.del_flag = 0 ORDER BY p.perm_code")
    List<String> listPermCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT * FROM sys_permission WHERE del_flag = 0 ORDER BY sort_no, id")
    List<SysPermission> listAll();

    @Select("SELECT COUNT(1) FROM sys_permission WHERE del_flag = 0")
    int countAll();
}
