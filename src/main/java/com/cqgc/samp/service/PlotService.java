package com.cqgc.samp.service;

import com.cqgc.samp.dto.PlotVO;

import java.util.List;

/**
 * 地块服务（API-10）。
 */
public interface PlotService {

    List<PlotVO> list(String crop, String keyword);
}
