package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.IotMetric;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 指标字典 Mapper。
 */
@Mapper
public interface IotMetricMapper {

    @Select("SELECT * FROM iot_metric WHERE del_flag = 0 ORDER BY id")
    List<IotMetric> listAll();

    @Select("SELECT * FROM iot_metric WHERE metric_code = #{code} AND del_flag = 0")
    IotMetric findByCode(@Param("code") String code);
}
