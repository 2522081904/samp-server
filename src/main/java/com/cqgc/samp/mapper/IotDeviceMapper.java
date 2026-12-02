package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.IotDevice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 设备台账 Mapper。
 */
@Mapper
public interface IotDeviceMapper {

    @Select("<script>SELECT * FROM iot_device WHERE del_flag = 0 "
            + "<if test='plotId != null'> AND plot_id = #{plotId}</if>"
            + "<if test='status != null and status != \"\"'> AND status = #{status}</if>"
            + "<if test='deviceType != null and deviceType != \"\"'> AND device_type = #{deviceType}</if>"
            + "<if test='keyword != null and keyword != \"\"'> AND (device_code LIKE CONCAT('%', #{keyword}, '%') "
            + "OR device_name LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + " ORDER BY id LIMIT #{offset}, #{size}</script>")
    List<IotDevice> listPage(@Param("plotId") Long plotId,
                             @Param("status") String status,
                             @Param("deviceType") String deviceType,
                             @Param("keyword") String keyword,
                             @Param("offset") int offset,
                             @Param("size") int size);

    @Select("<script>SELECT COUNT(1) FROM iot_device WHERE del_flag = 0 "
            + "<if test='plotId != null'> AND plot_id = #{plotId}</if>"
            + "<if test='status != null and status != \"\"'> AND status = #{status}</if>"
            + "<if test='deviceType != null and deviceType != \"\"'> AND device_type = #{deviceType}</if>"
            + "<if test='keyword != null and keyword != \"\"'> AND (device_code LIKE CONCAT('%', #{keyword}, '%') "
            + "OR device_name LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + "</script>")
    long countPage(@Param("plotId") Long plotId,
                   @Param("status") String status,
                   @Param("deviceType") String deviceType,
                   @Param("keyword") String keyword);

    @Select("SELECT * FROM iot_device WHERE id = #{id} AND del_flag = 0")
    IotDevice findById(@Param("id") Long id);

    @Select("SELECT * FROM iot_device WHERE device_code = #{code} AND del_flag = 0")
    IotDevice findByCode(@Param("code") String code);

    @Update("UPDATE iot_device SET last_online_at = #{time}, online = 1, update_time = NOW() WHERE id = #{id}")
    int markOnline(@Param("id") Long id, @Param("time") LocalDateTime time);

    /** 每个地块的设备数量 */
    @Select("SELECT plot_id AS plotId, COUNT(1) AS cnt FROM iot_device WHERE del_flag = 0 GROUP BY plot_id")
    List<Map<String, Object>> countByPlot();
}
