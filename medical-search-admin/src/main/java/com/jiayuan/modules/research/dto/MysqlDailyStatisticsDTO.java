package com.jiayuan.modules.research.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * Daily execution data volume from task_execution.
 */
@Data
@ApiModel("MySQL每日执行数据量")
public class MysqlDailyStatisticsDTO {

    @ApiModelProperty("统计日期，yyyy-MM-dd")
    private String statDate;

    @ApiModelProperty("当日执行数据量合计")
    private Long totalCount;
}
