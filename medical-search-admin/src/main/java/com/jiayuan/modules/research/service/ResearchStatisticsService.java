package com.jiayuan.modules.research.service;

import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import com.jiayuan.modules.research.dto.ResearchStatisticsSummaryRequest;
import com.jiayuan.modules.research.dto.EmpiOperationsSummaryDTO;
import com.jiayuan.modules.research.dto.OutpatientSummaryDTO;
import com.jiayuan.modules.research.dto.InpatientSummaryDTO;
import com.jiayuan.modules.research.dto.MedicalTechSummaryDTO;

import java.util.Map;

/**
 * Research data center statistics.
 */
public interface ResearchStatisticsService {

    Map<String, Object> overview(ResearchStatisticsRequest request);

    Map<String, Object> visitTrend(ResearchStatisticsRequest request);

    Map<String, Object> patientProfile(ResearchStatisticsRequest request);

    EmpiOperationsSummaryDTO empiOperations(ResearchStatisticsSummaryRequest request);

    OutpatientSummaryDTO outpatientSummary(ResearchStatisticsSummaryRequest request);

    InpatientSummaryDTO inpatientSummary(ResearchStatisticsSummaryRequest request);

    Map<String, Object> diseaseDistribution(ResearchStatisticsRequest request);

    MedicalTechSummaryDTO medicalTechSummary(ResearchStatisticsSummaryRequest request);
}