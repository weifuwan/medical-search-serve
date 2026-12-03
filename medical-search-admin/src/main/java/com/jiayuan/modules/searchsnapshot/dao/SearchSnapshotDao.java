package com.jiayuan.modules.searchsnapshot.dao;

import com.jiayuan.common.dao.BaseDao;
import com.jiayuan.modules.searchsnapshot.entity.SearchSnapshotEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检索结果快照 DAO
 */
@Mapper
public interface SearchSnapshotDao extends BaseDao<SearchSnapshotEntity> {
}
