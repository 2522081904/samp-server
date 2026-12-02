package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.SupItem;
import com.cqgc.samp.entity.SupPesticide;
import com.cqgc.samp.entity.SupRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

/**
 * 农资 / 农药 Mapper。
 */
@Mapper
public interface SupMapper {

    @Select("SELECT * FROM sup_item WHERE id = #{id} AND del_flag = 0")
    SupItem findItemById(@Param("id") Long id);

    @Update("UPDATE sup_item SET stock_qty = stock_qty - #{qty}, update_time = NOW() "
            + "WHERE id = #{id} AND del_flag = 0 AND stock_qty >= #{qty}")
    int decreaseStock(@Param("id") Long id, @Param("qty") BigDecimal qty);

    @Select("SELECT COUNT(1) FROM sup_record WHERE record_no = #{no}")
    int countRecordByNo(@Param("no") String no);

    @Insert("INSERT INTO sup_record (record_no, item_id, biz_type, qty, plot_id, operator_id, remark, "
            + "record_time, create_time, update_time, del_flag) VALUES (#{recordNo}, #{itemId}, #{bizType}, "
            + "#{qty}, #{plotId}, #{operatorId}, #{remark}, #{recordTime}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRecord(SupRecord record);

    @Select("SELECT COUNT(1) FROM sup_pesticide WHERE record_no = #{no}")
    int countPesticideByNo(@Param("no") String no);

    @Insert("INSERT INTO sup_pesticide (record_no, plot_id, batch_id, item_id, pesticide_name, dosage, "
            + "dilution, safety_days, spray_date, operator_id, create_time, update_time, del_flag) VALUES "
            + "(#{recordNo}, #{plotId}, #{batchId}, #{itemId}, #{pesticideName}, #{dosage}, #{dilution}, "
            + "#{safetyDays}, #{sprayDate}, #{operatorId}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPesticide(SupPesticide record);

    @Select("SELECT * FROM sup_pesticide WHERE id = #{id} AND del_flag = 0")
    SupPesticide findPesticideById(@Param("id") Long id);

    @Select("SELECT * FROM sup_pesticide WHERE plot_id = #{plotId} AND del_flag = 0 ORDER BY spray_date DESC")
    List<SupPesticide> listPesticideByPlot(@Param("plotId") Long plotId);

    @Select("SELECT COUNT(1) FROM sup_record WHERE record_no = #{no}")
    int existsRecordNo(@Param("no") String no);

    @Select("SELECT COUNT(1) FROM sup_pesticide WHERE record_no = #{no}")
    int existsPesticideNo(@Param("no") String no);

    @Select("SELECT * FROM sup_record WHERE del_flag = 0 ORDER BY record_time DESC, id DESC")
    List<SupRecord> listRecords();

    @Select("SELECT * FROM sup_pesticide WHERE del_flag = 0 ORDER BY spray_date DESC, id DESC")
    List<SupPesticide> listAllPesticides();

    @Select("SELECT * FROM sup_item WHERE del_flag = 0 ORDER BY id")
    List<SupItem> listItems();
}
