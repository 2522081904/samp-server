package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.AlrAlarm;
import com.cqgc.samp.entity.AnlDiagnosis;
import com.cqgc.samp.entity.OrdOrder;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 告警 / 订单 / AI 识别 Mapper。
 */
@Mapper
public interface AlarmOrderMapper {

    @Select("<script>SELECT * FROM alr_alarm WHERE del_flag = 0 "
            + "<if test='status != null and status != \"\"'> AND status = #{status}</if>"
            + "<if test='level != null and level != \"\"'> AND level = #{level}</if>"
            + "<if test='targetType != null and targetType != \"\"'> AND target_type = #{targetType}</if>"
            + " ORDER BY alarm_time DESC, id DESC LIMIT #{offset}, #{size}</script>")
    List<AlrAlarm> listAlarmPage(@Param("status") String status,
                                 @Param("level") String level,
                                 @Param("targetType") String targetType,
                                 @Param("offset") int offset,
                                 @Param("size") int size);

    @Select("<script>SELECT COUNT(1) FROM alr_alarm WHERE del_flag = 0 "
            + "<if test='status != null and status != \"\"'> AND status = #{status}</if>"
            + "<if test='level != null and level != \"\"'> AND level = #{level}</if>"
            + "<if test='targetType != null and targetType != \"\"'> AND target_type = #{targetType}</if>"
            + "</script>")
    long countAlarmPage(@Param("status") String status,
                        @Param("level") String level,
                        @Param("targetType") String targetType);

    @Select("SELECT * FROM alr_alarm WHERE id = #{id} AND del_flag = 0")
    AlrAlarm findAlarmById(@Param("id") Long id);

    @Update("UPDATE alr_alarm SET status = 'HANDLED', handle_by = #{handleBy}, handle_at = #{handleAt}, "
            + "handle_note = #{note}, update_time = NOW() WHERE id = #{id} AND del_flag = 0 AND status = 'OPEN'")
    int handleAlarm(@Param("id") Long id,
                    @Param("handleBy") Long handleBy,
                    @Param("handleAt") LocalDateTime handleAt,
                    @Param("note") String note);

    @Select("SELECT * FROM ord_order WHERE id = #{id} AND del_flag = 0")
    OrdOrder findOrderById(@Param("id") Long id);

    @Update("UPDATE ord_order SET status = 'SHIPPED', ship_at = #{shipAt}, express_no = #{expressNo}, "
            + "update_time = NOW() WHERE id = #{id} AND del_flag = 0 AND status = 'PAID'")
    int shipOrder(@Param("id") Long id,
                  @Param("shipAt") LocalDateTime shipAt,
                  @Param("expressNo") String expressNo);

    @Insert("INSERT INTO anl_diagnosis (diagnosis_no, plot_id, crop, image_url, symptom, disease_code, "
            + "disease_name, confidence, suggestion, operator_id, create_time, update_time, del_flag) VALUES "
            + "(#{diagnosisNo}, #{plotId}, #{crop}, #{imageUrl}, #{symptom}, #{diseaseCode}, #{diseaseName}, "
            + "#{confidence}, #{suggestion}, #{operatorId}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertDiagnosis(AnlDiagnosis diagnosis);

    @Select("SELECT COUNT(1) FROM anl_diagnosis WHERE diagnosis_no = #{no}")
    int countDiagnosisByNo(@Param("no") String no);
}
