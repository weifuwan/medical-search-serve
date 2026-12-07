package com.jiayuan.modules.research.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 科研数据中心统计日期范围。
 */
@Data
@ApiModel("科研统计日期范围")
public class ResearchStatisticsRequest {

    @ApiModelProperty("开始日期，格式 yyyy-MM-dd，包含当天")
    private String startDate;

    @ApiModelProperty("结束日期，格式 yyyy-MM-dd，包含当天")
    private String endDate;
}
