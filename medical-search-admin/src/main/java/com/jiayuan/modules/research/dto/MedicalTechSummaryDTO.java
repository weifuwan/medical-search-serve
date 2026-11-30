package com.jiayuan.modules.research.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 医技业务增量统计结果。
 */
@Data
@ApiModel("医技业务增量统计")
public class MedicalTechSummaryDTO {

    /** 检验申请记录数。 */
    @ApiModelProperty("新增检验申请数")
    private long laboratoryApplications;

    /** 检验报告明细记录数，按检验项目结果明细统计。 */
    @ApiModelProperty("新增检验结果数（检验报告明细记录）")
    private long laboratoryResults;

    /** 检查申请记录数。 */
      @ApiModelProperty("新增检查申请数")
    private long examinationApplications;

    /** 检查报告记录数。 */
    @ApiModelProperty("新增检查报告数")
    private long examinationReports;
}
