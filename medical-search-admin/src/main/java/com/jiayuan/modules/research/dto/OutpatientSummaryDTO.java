package com.jiayuan.modules.research.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 门诊业务增量统计结果。
 */
@Data
@ApiModel("门诊业务增量统计")
public class OutpatientSummaryDTO {

    /** 门诊就诊明细记录数。 */
    @ApiModelProperty("新增门诊就诊记录数")
    private long outpatientVisitRecords;

    /** 门诊病历信息记录数。 */
    @ApiModelProperty("新增门诊病历数")
    private long outpatientMedicalRecords;

    /** 门诊处方记录数，排除已删除的处方明细。 */
    @ApiModelProperty("新增门诊处方数")
    private long outpatientPrescriptions;

    /** 门诊域内检查申请与检查报告记录数之和。 */
    @ApiModelProperty("新增门诊检查申请/报告数（门诊检查申请数与检查报告数之和）")
    private long outpatientCheckApplicationReports;
}
