package com.jiayuan.modules.searchsnapshot.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 快照记录分页
 */
@Data
public class SearchSnapshotRecordPageDTO {

    private List<Map<String, String>> columns;
    private List<Map<String, Object>> list;
    private Long total;
    private Integer current;
    private Integer pageSize;
}
