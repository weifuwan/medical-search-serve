package com.jiayuan.modules.searchsnapshot.service;

import com.jiayuan.common.page.PageData;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotCreateDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotQuotaDTO;
import com.jiayuan.modules.searchsnapshot.dto.SearchSnapshotRecordPageDTO;

/**
 * 检索结果快照服务
 */
public interface SearchSnapshotService {

    SearchSnapshotDTO create(SearchSnapshotCreateDTO dto);

    PageData<SearchSnapshotDTO> page(int current, int pageSize, String name);

    SearchSnapshotDTO detail(Long id);

    SearchSnapshotRecordPageDTO records(Long id, int current, int pageSize);

    SearchSnapshotQuotaDTO quota();

    void delete(Long id);
}
