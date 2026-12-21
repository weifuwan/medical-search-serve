package com.jiayuan.modules.research.service;

import com.jiayuan.modules.research.dto.OracleDailyStatisticsDTO;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;

import java.util.List;

/**
 * 科研数据中心基础统计服务。
 */
public interface ResearchStatisticsService {

    long totalPatients(ResearchStatisticsRequest request);

    long totalCases(ResearchStatisticsRequest request);

    long totalFields();

    String lastUpdateTime();

    long totalOracleExecutionDataCount();

    List<OracleDailyStatisticsDTO> dailyOracleExecutionDataCount(ResearchStatisticsRequest request);
}
