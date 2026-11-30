package com.jiayuan.modules.research.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 四个业务增量汇总接口共用的日期筛选条件。
 *
 * <p>与趋势、Top N 统计使用的 ResearchStatisticsRequest 分开，
 * 避免增量汇总接口暴露无实际用途的 interval 和 topSize 参数。</p>
 */
@Data
@ApiModel("科研业务增量汇总查询条件")
public class ResearchStatisticsSummaryRequest {

    /** 统计开始日期，格式 yyyy-MM-dd，包含当天。 */
    @ApiModelProperty("开始日期，格式 yyyy-MM-dd，包含当天")
    private String startDate;

    /** 统计结束日期，格式 yyyy-MM-dd，包含当天。 */
    @ApiModelProperty("结束日期，格式 yyyy-MM-dd，包含当天")
    private String endDate;
}
