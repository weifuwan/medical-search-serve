package com.jiayuan.modules.research.controller;

import com.jiayuan.common.utils.Result;
import com.jiayuan.modules.research.dto.OracleDailyStatisticsDTO;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import com.jiayuan.modules.research.service.ResearchStatisticsService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

/**
 * 科研数据中心基础统计接口。
 */
@RestController
@RequestMapping("research/statistics")
@Api(tags = "科研数据中心统计")
public class ResearchStatisticsController {

    @Resource
    private ResearchStatisticsService researchStatisticsService;

    @GetMapping("total-patients")
    @ApiOperation("总患者数")
    public Result<Long> totalPatients(@ModelAttribute ResearchStatisticsRequest request) {
        return Result.ok(researchStatisticsService.totalPatients(request));
    }

    @GetMapping("total-cases")
    @ApiOperation("总病例数，按 visit_no 去重")
    public Result<Long> totalCases(@ModelAttribute ResearchStatisticsRequest request) {
        return Result.ok(researchStatisticsService.totalCases(request));
    }

    @GetMapping("total-fields")
    @ApiOperation("字段总数")
    public Result<Long> totalFields() {
        return Result.ok(researchStatisticsService.totalFields());
    }

    @GetMapping("last-update-time")
    @ApiOperation("最近就诊日期，按 visit_date 最大值")
    public Result<String> lastUpdateTime() {
        return Result.ok(researchStatisticsService.lastUpdateTime());
    }

    @GetMapping("oracle/total")
    @ApiOperation("Oracle任务执行数据总量，汇总 CBDSES_YAK_EXECUTION_METRIC.EXECUTION_DATA_COUNT")
    public Result<Long> totalOracleExecutionDataCount() {
        return Result.ok(researchStatisticsService.totalOracleExecutionDataCount());
    }

    @GetMapping("oracle/daily")
    @ApiOperation("Yak Ops执行数据量按天统计")
    public Result<List<OracleDailyStatisticsDTO>> dailyOracleExecutionDataCount(@ModelAttribute ResearchStatisticsRequest request) {
        return Result.ok(researchStatisticsService.dailyOracleExecutionDataCount(request));
    }
}
