package com.jiayuan.modules.research.service.impl;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.research.component.ResearchStatisticsEsComponent;
import com.jiayuan.modules.research.dao.OracleExecutionStatisticsDao;
import com.jiayuan.modules.research.dto.OracleDailyStatisticsDTO;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import com.jiayuan.modules.research.service.ResearchStatisticsService;
import com.jiayuan.modules.template.service.TableFieldService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.time.format.DateTimeParseException;

/**
 * 校验日期范围，并将统计请求委托给对应的数据访问组件。
 */
@Service
@RequiredArgsConstructor
public class ResearchStatisticsServiceImpl implements ResearchStatisticsService {

    private final ResearchStatisticsEsComponent esComponent;
    private final TableFieldService tableFieldService;
    private final OracleExecutionStatisticsDao oracleExecutionStatisticsDao;

    @Override
    public long totalPatients(ResearchStatisticsRequest request) {
        return esComponent.totalPatients(normalize(request));
    }

    @Override
    public long totalCases(ResearchStatisticsRequest request) {
        return esComponent.totalCases(normalize(request));
    }

    @Override
    public long totalFields() {
        return tableFieldService.countVisibleEffectiveFields();
    }

    @Override
    public String lastUpdateTime() {
        return esComponent.lastUpdateTime();
    }

    @Override
    public long totalOracleExecutionDataCount() {
        Long total = oracleExecutionStatisticsDao.sumExecutionDataCount();
        if (total == null) {
            return 0L;
        }
        return total;
    }

    @Override
    public List<OracleDailyStatisticsDTO> dailyOracleExecutionDataCount(ResearchStatisticsRequest request) {
        ResearchStatisticsRequest normalized = normalize(request);
        if (StringUtils.isBlank(normalized.getStartDate()) || StringUtils.isBlank(normalized.getEndDate())) {
            throw new BizException("按日统计必须同时提供 startDate 和 endDate");
        }

        LocalDate startDate = LocalDate.parse(normalized.getStartDate());
        LocalDate endDateExclusive = LocalDate.parse(normalized.getEndDate()).plusDays(1);
        LocalDateTime startTime = startDate.atStartOfDay();
        LocalDateTime endTime = endDateExclusive.atStartOfDay();
        return oracleExecutionStatisticsDao.sumExecutionDataCountByDay(Timestamp.valueOf(startTime), Timestamp.valueOf(endTime));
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

        if (StringUtils.isNotBlank(normalized.getStartDate())) {
            normalized.setStartDate(normalized.getStartDate().trim());
        }
        if (StringUtils.isNotBlank(normalized.getEndDate())) {
            normalized.setEndDate(normalized.getEndDate().trim());
        }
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
