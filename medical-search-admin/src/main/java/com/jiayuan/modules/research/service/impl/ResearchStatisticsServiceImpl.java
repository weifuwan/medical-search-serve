package com.jiayuan.modules.research.service.impl;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.research.component.ResearchStatisticsEsComponent;
import com.jiayuan.modules.research.provider.EmpiOperationsSummaryProvider;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import com.jiayuan.modules.research.dto.ResearchStatisticsSummaryRequest;
import com.jiayuan.modules.research.dto.EmpiOperationsSummaryDTO;
import com.jiayuan.modules.research.dto.OutpatientSummaryDTO;
import com.jiayuan.modules.research.dto.InpatientSummaryDTO;
import com.jiayuan.modules.research.dto.MedicalTechSummaryDTO;
import com.jiayuan.modules.research.service.ResearchStatisticsService;
import com.jiayuan.modules.template.service.TableFieldService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * Validates common query parameters and delegates ES aggregation work.
 */
@Service
@RequiredArgsConstructor
public class ResearchStatisticsServiceImpl implements ResearchStatisticsService {

    private final ResearchStatisticsEsComponent esComponent;
    private final TableFieldService tableFieldService;
    private final EmpiOperationsSummaryProvider empiOperationsSummaryProvider;

    @Override
    public Map<String, Object> overview(ResearchStatisticsRequest request) {
        ResearchStatisticsRequest normalized = normalize(request);
        return esComponent.overview(normalized, tableFieldService.findList().size());
    }

    @Override
    public Map<String, Object> visitTrend(ResearchStatisticsRequest request) {
        return esComponent.visitTrend(normalize(request));
    }

    @Override
    public Map<String, Object> patientProfile(ResearchStatisticsRequest request) {
        return esComponent.patientProfile(normalize(request));
    }

    @Override
    public EmpiOperationsSummaryDTO empiOperations(ResearchStatisticsSummaryRequest request) {
        return empiOperationsSummaryProvider.getSummary(normalizeSummary(request));
    }

    @Override
    public OutpatientSummaryDTO outpatientSummary(ResearchStatisticsSummaryRequest request) {
        return esComponent.outpatientSummary(normalizeSummary(request));
    }

    @Override
    public InpatientSummaryDTO inpatientSummary(ResearchStatisticsSummaryRequest request) {
        return esComponent.inpatientSummary(normalizeSummary(request));
    }

    @Override
    public Map<String, Object> diseaseDistribution(ResearchStatisticsRequest request) {
        return esComponent.diseaseDistribution(normalize(request));
    }

    @Override
    public MedicalTechSummaryDTO medicalTechSummary(ResearchStatisticsSummaryRequest request) {
        return esComponent.medicalTechSummary(normalizeSummary(request));
    }

    /**
     * 校验增量汇总接口的日期范围。此类接口不需要趋势粒度或 Top N 参数。
     */
    private ResearchStatisticsSummaryRequest normalizeSummary(ResearchStatisticsSummaryRequest request) {
        ResearchStatisticsSummaryRequest normalized = request == null
                ? new ResearchStatisticsSummaryRequest()
                : request;

        LocalDate start = parseDate(normalized.getStartDate(), "开始日期");
        LocalDate end = parseDate(normalized.getEndDate(), "结束日期");
        if (start != null && end != null && end.isBefore(start)) {
            throw new BizException("结束日期不能早于开始日期");
        }
        if (StringUtils.isNotBlank(normalized.getStartDate())) {
            normalized.setStartDate(normalized.getStartDate().trim());
        }
        if (StringUtils.isNotBlank(normalized.getEndDate())) {
            normalized.setEndDate(normalized.getEndDate().trim());
        }
        return normalized;
    }

    private ResearchStatisticsRequest normalize(ResearchStatisticsRequest request) {
        ResearchStatisticsRequest normalized = request == null
                ? new ResearchStatisticsRequest()
                : request;

        LocalDate start = parseDate(normalized.getStartDate(), "开始日期");
        LocalDate end = parseDate(normalized.getEndDate(), "结束日期");
        if (start != null && end != null && end.isBefore(start)) {
            throw new BizException("结束日期不能早于开始日期");
        }

        String interval = StringUtils.isBlank(normalized.getInterval())
                ? "month"
                : normalized.getInterval().trim().toLowerCase();
        if (!"day".equals(interval) && !"week".equals(interval) && !"month".equals(interval)) {
            throw new BizException("趋势粒度仅支持 day、week、month");
        }
        normalized.setInterval(interval);

        Integer topSize = normalized.getTopSize() == null ? 10 : normalized.getTopSize();
        if (topSize < 1 || topSize > 50) {
            throw new BizException("topSize 必须在 1 到 50 之间");
        }
        normalized.setTopSize(topSize);
        return normalized;
    }

    private LocalDate parseDate(String value, String label) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BizException(label + "格式不正确，请使用 yyyy-MM-dd");
        }
    }
}