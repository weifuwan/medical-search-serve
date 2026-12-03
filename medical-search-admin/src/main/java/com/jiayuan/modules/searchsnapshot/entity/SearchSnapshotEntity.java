package com.jiayuan.modules.searchsnapshot.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.jiayuan.common.entity.BaseDomain;
import lombok.Data;

import java.util.Date;

/**
 * 检索结果快照
 */
@Data
@TableName("cbdses_search_snapshot")
public class SearchSnapshotEntity extends BaseDomain {

    private String name;
    private String remark;
    private String expression;
    private Integer dimension;
    private Long templateId;
    private String orderTableCode;
    private String orderFieldCode;
    private String orderMode;
    private String columnsJson;
    private Long totalCount;
    private Long savedCount;
    private Long fileSize;
    private Integer chunkCount;
    private String storagePath;
    private String status;
    private String errorMessage;
    private String createUserName;
    private Date expireDate;
}
