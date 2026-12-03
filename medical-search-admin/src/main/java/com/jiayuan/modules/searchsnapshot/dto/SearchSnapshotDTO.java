package com.jiayuan.modules.searchsnapshot.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 检索结果快照
 */
@Data
@ApiModel(value = "检索结果快照")
public class SearchSnapshotDTO {

    private Long id;
    private String name;
    private String remark;
    private Integer dimension;
    private String expression;
    private Long templateId;
    private Long totalCount;
    private Long savedCount;
    private Long fileSize;
    private Integer chunkCount;
    private String status;
    private String errorMessage;
    private String createUserName;
    private Date createDate;
    private Date expireDate;

    @ApiModelProperty(value = "结果字段")
    private List<Map<String, String>> columns;
}
