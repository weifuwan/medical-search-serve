package com.jiayuan.modules.research.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 住院业务增量统计结果。
 */
@Data
@ApiModel("住院业务增量统计")
public class InpatientSummaryDTO {

    /** 住院病案首页记录数。 */
    @ApiModelProperty("新增住院病案数")
    private long inpatientCaseFiles;

    /** 住院入院记录数。 */
    @ApiModelProperty("新增入院记录数")
    private long admissionRecords;

    /** 出院小结记录数。 */
    @ApiModelProperty("新增出院小结数")
    private long dischargeSummaries;

    /** 首次病程、日常病程及术后首次病程记录数之和。 */
    @ApiModelProperty("新增病程记录数（首次病程、日常病程、术后首次病程记录之和）")
    private long courseRecords;

    /** 药品医嘱与其他医嘱记录数之和。 */
    @ApiModelProperty("新增医嘱数（住院药品医嘱与住院其他医嘱之和）")
    private long medicalOrders;

    /** 一般护理记录数。 */
    @ApiModelProperty("新增护理记录数")
    private long nursingRecords;

    /** 一般手术记录与手麻手术记录数之和。 */
    @ApiModelProperty("新增手术记录数（一般手术记录与手麻手术记录之和）")
    private long surgeryRecords;

    /** 麻醉记录与麻醉术后访视记录数之和。 */
    @ApiModelProperty("新增麻醉记录/术后随访数（麻醉记录与麻醉术后访视记录之和）")
    private long anesthesiaAndPostoperativeFollowUpRecords;
}
