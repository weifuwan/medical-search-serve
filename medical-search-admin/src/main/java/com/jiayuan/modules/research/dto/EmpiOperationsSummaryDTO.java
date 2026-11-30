package com.jiayuan.modules.research.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * EMPI 患者索引业务增量统计结果。
 */
@Data
@ApiModel("EMPI 患者业务增量统计")
public class EmpiOperationsSummaryDTO {

    /** 新增主索引患者数量。 */
    @ApiModelProperty("新增主索引患者数")
    private long newMasterPatients;

    /** 患者合并数量。 */
    @ApiModelProperty("新增合并患者数")
    private long mergedPatients;

    /** 患者拆分数量。 */
    @ApiModelProperty("新增拆分患者数")
    private long splitPatients;

    /** 患者去重记录数量。 */
    @ApiModelProperty("新增去重记录数")
    private long deduplicatedRecords;
}
