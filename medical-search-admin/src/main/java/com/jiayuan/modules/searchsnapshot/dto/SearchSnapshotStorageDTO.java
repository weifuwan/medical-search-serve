package com.jiayuan.modules.searchsnapshot.dto;

import lombok.Data;

/**
 * 检索结果快照所在磁盘的资源信息。
 */
@Data
public class SearchSnapshotStorageDTO {

    private Boolean available;
    private String storagePath;
    private String errorMessage;

    private Long totalSpaceBytes;
    private Long usedSpaceBytes;
    private Long availableSpaceBytes;

    private Long snapshotUsedBytes;
    private Long minFreeSpaceBytes;
    private Long configuredMaxSizeBytes;
    private Long maxConfigurableSizeBytes;
    private Long maxConfigurableSizeGb;
}
