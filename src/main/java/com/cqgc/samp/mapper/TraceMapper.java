package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.TrcBatch;
import com.cqgc.samp.entity.TrcCode;
import com.cqgc.samp.entity.TrcInspect;
import com.cqgc.samp.entity.TrcPushReceipt;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 采收批次 / 溯源码 / 检测报告 / 开放接口回执 Mapper。
 */
@Mapper
public interface TraceMapper {

    @Select("SELECT * FROM trc_batch WHERE id = #{id} AND del_flag = 0")
    TrcBatch findBatchById(@Param("id") Long id);

    @Select("SELECT * FROM trc_batch WHERE batch_no = #{batchNo} AND del_flag = 0")
    TrcBatch findBatchByNo(@Param("batchNo") String batchNo);

    @Select("SELECT COUNT(1) FROM trc_batch WHERE batch_no = #{batchNo}")
    int countBatchByNo(@Param("batchNo") String batchNo);

    @Insert("INSERT INTO trc_batch (batch_no, plot_id, crop, harvest_date, qty_kg, quality_grade, status, "
            + "operator_id, create_time, update_time, del_flag) VALUES (#{batchNo}, #{plotId}, #{crop}, "
            + "#{harvestDate}, #{qtyKg}, #{qualityGrade}, #{status}, #{operatorId}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertBatch(TrcBatch batch);

    @Select("SELECT * FROM trc_code WHERE trace_code = #{code} AND del_flag = 0")
    TrcCode findCode(@Param("code") String code);

    @Select("SELECT COUNT(1) FROM trc_code WHERE trace_code = #{code}")
    int countCode(@Param("code") String code);

    @Insert("INSERT INTO trc_code (trace_code, batch_id, qr_url, status, scan_count, expire_date, request_id, "
            + "create_time, update_time, del_flag) VALUES (#{traceCode}, #{batchId}, #{qrUrl}, #{status}, "
            + "#{scanCount}, #{expireDate}, #{requestId}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCode(TrcCode code);

    @Update("UPDATE trc_code SET scan_count = scan_count + 1, update_time = NOW() WHERE id = #{id}")
    int increaseScan(@Param("id") Long id);

    @Select("SELECT * FROM trc_inspect WHERE batch_id = #{batchId} AND del_flag = 0 ORDER BY inspect_date DESC")
    List<TrcInspect> listInspectByBatch(@Param("batchId") Long batchId);

    @Select("SELECT COUNT(1) FROM trc_inspect WHERE report_no = #{no}")
    int countInspectByNo(@Param("no") String no);

    @Insert("INSERT INTO trc_inspect (report_no, batch_id, item, result, value_text, standard, agency, "
            + "inspect_date, create_time, update_time, del_flag) VALUES (#{reportNo}, #{batchId}, #{item}, "
            + "#{result}, #{valueText}, #{standard}, #{agency}, #{inspectDate}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertInspect(TrcInspect inspect);

    @Select("SELECT COUNT(1) FROM trc_batch WHERE batch_no = #{batchNo}")
    int existsBatchNo(@Param("batchNo") String batchNo);

    @Select("SELECT COUNT(1) FROM trc_code WHERE trace_code = #{code}")
    int existsCode(@Param("code") String code);

    @Select("SELECT COUNT(1) FROM trc_inspect WHERE report_no = #{no}")
    int existsInspectNo(@Param("no") String no);

    @Select("SELECT * FROM trc_batch WHERE del_flag = 0 ORDER BY harvest_date DESC, id DESC")
    List<TrcBatch> listAllBatches();

    @Select("SELECT * FROM trc_inspect WHERE del_flag = 0 ORDER BY inspect_date DESC, id DESC")
    List<TrcInspect> listAllInspects();

    @Select("SELECT COUNT(1) FROM trc_push_receipt WHERE receipt_no = #{no}")
    int existsReceiptNo(@Param("no") String no);

    @Select("SELECT * FROM trc_push_receipt WHERE app_key = #{appKey} AND batch_no = #{batchNo} AND del_flag = 0 "
            + "ORDER BY id DESC LIMIT 1")
    TrcPushReceipt findReceipt(@Param("appKey") String appKey, @Param("batchNo") String batchNo);

    @Insert("INSERT INTO trc_push_receipt (receipt_no, app_key, batch_no, received_count, body_hash, "
            + "create_time, update_time, del_flag) VALUES (#{receiptNo}, #{appKey}, #{batchNo}, "
            + "#{receivedCount}, #{bodyHash}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertReceipt(TrcPushReceipt receipt);
}
