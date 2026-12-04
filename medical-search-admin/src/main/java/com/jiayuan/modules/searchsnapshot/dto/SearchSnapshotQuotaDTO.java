package com.jiayuan.modules.searchsnapshot.dto;

import lombok.Data;

/**
 * 快照存储配额
 */
@Data
public class SearchSnapshotQuotaDTO {

    private Boolean enabled;
    private Integer maxRecords;
    private Integer maxPeople;
    private Long maxFileSizeBytes;
    private Long totalSizeBytes;
    private Long usedSizeBytes;
    private Integer maxUserSnapshots;
    private Integer userSnapshotCount;
    private Integer retentionDays;
    private Integer maxConcurrent;
    private Integer runningTasks;
}
