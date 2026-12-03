package com.jiayuan.modules.searchsnapshot.dto;

import com.jiayuan.modules.search.request.SearchRequest;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 创建检索结果快照
 */
@Data
@ApiModel(value = "创建检索结果快照")
public class SearchSnapshotCreateDTO {

    @NotBlank(message = "请输入快照名称")
    @ApiModelProperty(value = "快照名称", required = true)
    private String name;

    @ApiModelProperty(value = "备注")
    private String remark;

    @Valid
    @NotNull(message = "检索参数不能为空")
    @ApiModelProperty(value = "检索参数", required = true)
    private SearchRequest searchRequest;
}
