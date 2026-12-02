package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.CtlCommand;
import com.cqgc.samp.entity.CtlLog;
import com.cqgc.samp.entity.CtlStrategy;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 控制指令 / 日志 / 策略 Mapper。
 */
@Mapper
public interface CtlMapper {

    @Insert("INSERT INTO ctl_command (command_no, device_id, plot_id, action, params, status, command_source, "
            + "request_id, operator_id, sent_at, create_time, update_time, del_flag) VALUES (#{commandNo}, "
            + "#{deviceId}, #{plotId}, #{action}, #{params}, #{status}, #{commandSource}, #{requestId}, "
            + "#{operatorId}, #{sentAt}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCommand(CtlCommand command);

    @Insert("INSERT INTO ctl_log (command_id, device_id, action, result, detail, operator_id, log_time, "
            + "create_time, update_time, del_flag) VALUES (#{commandId}, #{deviceId}, #{action}, #{result}, "
            + "#{detail}, #{operatorId}, #{logTime}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertLog(CtlLog log);

    @Insert("INSERT INTO ctl_strategy (strategy_name, plot_id, device_id, metric_code, operator, threshold, "
            + "action, action_params, enabled, create_by, create_time, update_time, del_flag) VALUES "
            + "(#{strategyName}, #{plotId}, #{deviceId}, #{metricCode}, #{operator}, #{threshold}, #{action}, "
            + "#{actionParams}, #{enabled}, #{createBy}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertStrategy(CtlStrategy strategy);

    @Select("SELECT * FROM ctl_strategy WHERE id = #{id} AND del_flag = 0")
    CtlStrategy findStrategyById(@Param("id") Long id);

    @Select("SELECT COUNT(1) FROM ctl_strategy WHERE del_flag = 0 AND strategy_name = #{name}")
    int countStrategyByName(@Param("name") String name);

    @Select("<script>SELECT l.* FROM ctl_log l WHERE l.del_flag = 0 "
            + "<if test='deviceId != null'> AND l.device_id = #{deviceId}</if>"
            + "<if test='result != null and result != \"\"'> AND l.result = #{result}</if>"
            + "<if test='action != null and action != \"\"'> AND l.action = #{action}</if>"
            + " ORDER BY l.log_time DESC, l.id DESC LIMIT #{offset}, #{size}</script>")
    List<CtlLog> listLogPage(@Param("deviceId") Long deviceId,
                             @Param("result") String result,
                             @Param("action") String action,
                             @Param("offset") int offset,
                             @Param("size") int size);

    @Select("<script>SELECT COUNT(1) FROM ctl_log l WHERE l.del_flag = 0 "
            + "<if test='deviceId != null'> AND l.device_id = #{deviceId}</if>"
            + "<if test='result != null and result != \"\"'> AND l.result = #{result}</if>"
            + "<if test='action != null and action != \"\"'> AND l.action = #{action}</if>"
            + "</script>")
    long countLogPage(@Param("deviceId") Long deviceId,
                      @Param("result") String result,
                      @Param("action") String action);

    @Select("SELECT * FROM ctl_command WHERE command_no = #{no} AND del_flag = 0")
    CtlCommand findCommandByNo(@Param("no") String no);

    @Select("SELECT COUNT(1) FROM ctl_command WHERE command_no = #{no}")
    int existsCommandNo(@Param("no") String no);

    @Select("SELECT * FROM ctl_command WHERE id = #{id} AND del_flag = 0")
    CtlCommand findCommandById(@Param("id") Long id);
}
