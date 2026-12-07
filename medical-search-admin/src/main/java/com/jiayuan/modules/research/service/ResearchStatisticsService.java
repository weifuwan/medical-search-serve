package com.jiayuan.modules.research.service;

import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;

/**
 * 科研数据中心基础统计服务。
 */
public interface ResearchStatisticsService {

    long totalPatients(ResearchStatisticsRequest request);

    long totalCases(ResearchStatisticsRequest request);

    long totalFields();

    String lastUpdateTime();
}
