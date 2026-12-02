package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.IotTelemetry;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 遥测数据 Mapper。
 */
@Mapper
public interface IotTelemetryMapper {

    @Insert("<script>INSERT INTO iot_telemetry "
            + "(device_id, plot_id, metric_code, metric_value, unit, collect_time, create_time, update_time, del_flag) VALUES "
            + "<foreach collection='list' item='it' separator=','>"
            + "(#{it.deviceId}, #{it.plotId}, #{it.metricCode}, #{it.metricValue}, #{it.unit}, "
            + "#{it.collectTime}, NOW(), NOW(), 0)"
            + "</foreach></script>")
    int batchInsert(@Param("list") List<IotTelemetry> list);

    /** 每个设备每个指标取最近一条 */
    @Select("<script>SELECT t.* FROM iot_telemetry t "
            + "JOIN (SELECT device_id, metric_code, MAX(collect_time) AS mt FROM iot_telemetry "
            + "WHERE del_flag = 0 "
            + "<if test='plotId != null'> AND plot_id = #{plotId}</if>"
            + " GROUP BY device_id, metric_code) m "
            + "ON m.device_id = t.device_id AND m.metric_code = t.metric_code AND m.mt = t.collect_time "
            + "WHERE t.del_flag = 0 ORDER BY t.device_id, t.metric_code</script>")
    List<IotTelemetry> listLatest(@Param("plotId") Long plotId);

    @Select("<script>SELECT * FROM iot_telemetry WHERE del_flag = 0 "
            + "<if test='deviceId != null'> AND device_id = #{deviceId}</if>"
            + "<if test='plotId != null'> AND plot_id = #{plotId}</if>"
            + "<if test='metricCode != null and metricCode != \"\"'> AND metric_code = #{metricCode}</if>"
            + "<if test='startTime != null'> AND collect_time &gt;= #{startTime}</if>"
            + "<if test='endTime != null'> AND collect_time &lt;= #{endTime}</if>"
            + " ORDER BY collect_time DESC LIMIT #{offset}, #{size}</script>")
    List<IotTelemetry> listHistory(@Param("deviceId") Long deviceId,
                                   @Param("plotId") Long plotId,
                                   @Param("metricCode") String metricCode,
                                   @Param("startTime") LocalDateTime startTime,
                                   @Param("endTime") LocalDateTime endTime,
                                   @Param("offset") int offset,
                                   @Param("size") int size);

    @Select("<script>SELECT COUNT(1) FROM iot_telemetry WHERE del_flag = 0 "
            + "<if test='deviceId != null'> AND device_id = #{deviceId}</if>"
            + "<if test='plotId != null'> AND plot_id = #{plotId}</if>"
            + "<if test='metricCode != null and metricCode != \"\"'> AND metric_code = #{metricCode}</if>"
            + "<if test='startTime != null'> AND collect_time &gt;= #{startTime}</if>"
            + "<if test='endTime != null'> AND collect_time &lt;= #{endTime}</if>"
            + "</script>")
    long countHistory(@Param("deviceId") Long deviceId,
                      @Param("plotId") Long plotId,
                      @Param("metricCode") String metricCode,
                      @Param("startTime") LocalDateTime startTime,
                      @Param("endTime") LocalDateTime endTime);
}
