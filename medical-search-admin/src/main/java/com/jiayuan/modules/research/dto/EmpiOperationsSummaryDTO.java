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

    /** 新增主索引患者数，包含初次导入、增量导入和创建患者三类操作。 */
    @ApiModelProperty("新增主索引患者数（operate_type：1 初次导入、2 增量导入、3 创建患者）")
    private long newMasterPatients;

    /** 合并患者操作数，对应 EMPI 操作类型 5。 */
    @ApiModelProperty("新增合并患者数（operate_type：5）")
    private long mergedPatients;

    /** 拆分患者操作数，对应 EMPI 操作类型 6。 */
    @ApiModelProperty("新增拆分患者数（operate_type：6）")
    private long splitPatients;

    /** 疑似重复确认数，对应 EMPI 操作类型 7。 */
    @ApiModelProperty("新增去重记录数（operate_type：7，疑似确认）")
    private long deduplicatedRecords;
}
