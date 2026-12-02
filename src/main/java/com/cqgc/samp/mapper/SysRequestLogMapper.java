package com.cqgc.samp.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 幂等请求记录 Mapper。
 */
@Mapper
public interface SysRequestLogMapper {

    @Select("SELECT COUNT(1) FROM sys_request_log "
            + "WHERE request_id = #{requestId} AND del_flag = 0 "
            + "AND create_time >= DATE_SUB(NOW(), INTERVAL #{hours} HOUR)")
    int countRecent(@Param("requestId") String requestId, @Param("hours") int hours);

    @Insert("INSERT INTO sys_request_log (request_id, request_uri, create_time, update_time, del_flag) "
            + "VALUES (#{requestId}, #{requestUri}, NOW(), NOW(), 0)")
    int insert(@Param("requestId") String requestId, @Param("requestUri") String requestUri);

    @Delete("DELETE FROM sys_request_log WHERE request_id = #{requestId}")
    int deleteByRequestId(@Param("requestId") String requestId);
}
