package com.cqgc.samp.mapper;

import com.cqgc.samp.entity.FarmPlot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 地块 Mapper。
 */
@Mapper
public interface FarmPlotMapper {

    @Select("<script>SELECT * FROM farm_plot WHERE del_flag = 0 "
            + "<if test='crop != null and crop != \"\"'> AND crop = #{crop}</if>"
            + "<if test='keyword != null and keyword != \"\"'> AND (plot_code LIKE CONCAT('%', #{keyword}, '%') "
            + "OR plot_name LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + " ORDER BY id</script>")
    List<FarmPlot> listAll(@Param("crop") String crop, @Param("keyword") String keyword);

    @Select("SELECT * FROM farm_plot WHERE id = #{id} AND del_flag = 0")
    FarmPlot findById(@Param("id") Long id);

    @Select("SELECT COUNT(1) FROM farm_plot WHERE del_flag = 0")
    long countAll();
}
