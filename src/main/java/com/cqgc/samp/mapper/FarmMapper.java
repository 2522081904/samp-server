package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.FarmOrder;
import com.cqgc.samp.entity.FarmPlan;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 农事计划 / 工单 Mapper。
 */
@Mapper
public interface FarmMapper {

    @Insert("INSERT INTO farm_plan (plan_no, plan_name, plot_id, crop, work_type, plan_start, plan_end, "
            + "owner_id, status, remark, create_time, update_time, del_flag) VALUES (#{planNo}, #{planName}, "
            + "#{plotId}, #{crop}, #{workType}, #{planStart}, #{planEnd}, #{ownerId}, #{status}, #{remark}, "
            + "NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPlan(FarmPlan plan);

    @Select("SELECT COUNT(1) FROM farm_plan WHERE plan_no = #{planNo}")
    int countPlanByNo(@Param("planNo") String planNo);

    @Select("SELECT COUNT(1) FROM farm_plan WHERE plan_no = #{planNo}")
    int existsPlanNo(@Param("planNo") String planNo);

    @Select("SELECT COUNT(1) FROM farm_order WHERE order_no = #{orderNo}")
    int existsOrderNo(@Param("orderNo") String orderNo);

    @Select("SELECT * FROM farm_plan WHERE plot_id = #{plotId} AND del_flag = 0 ORDER BY plan_start DESC, id DESC")
    List<FarmPlan> listPlanByPlot(@Param("plotId") Long plotId);

    @Select("SELECT * FROM farm_order WHERE plan_id = #{planId} AND del_flag = 0 ORDER BY id DESC")
    List<FarmOrder> listOrderByPlan(@Param("planId") Long planId);

    @Select("SELECT * FROM farm_plan WHERE id = #{id} AND del_flag = 0")
    FarmPlan findPlanById(@Param("id") Long id);

    @Insert("INSERT INTO farm_order (order_no, plan_id, plot_id, work_type, worker_id, status, create_time, "
            + "update_time, del_flag) VALUES (#{orderNo}, #{planId}, #{plotId}, #{workType}, #{workerId}, "
            + "#{status}, NOW(), NOW(), 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOrder(FarmOrder order);

    @Select("SELECT COUNT(1) FROM farm_order WHERE order_no = #{orderNo}")
    int countOrderByNo(@Param("orderNo") String orderNo);

    @Select("SELECT * FROM farm_order WHERE id = #{id} AND del_flag = 0")
    FarmOrder findOrderById(@Param("id") Long id);

    @Update("UPDATE farm_order SET status = 'RUNNING', checkin_at = #{checkinAt}, checkin_lng = #{lng}, "
            + "checkin_lat = #{lat}, update_time = NOW() WHERE id = #{id} AND del_flag = 0")
    int checkin(@Param("id") Long id,
                @Param("checkinAt") LocalDateTime checkinAt,
                @Param("lng") BigDecimal lng,
                @Param("lat") BigDecimal lat);
}
