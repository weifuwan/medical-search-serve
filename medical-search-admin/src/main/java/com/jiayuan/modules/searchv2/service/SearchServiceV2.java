package com.jiayuan.modules.searchv2.service;

import com.jiayuan.modules.search.request.SearchRequest;
import com.jiayuan.modules.searchv2.modal.SearchVo;

/**
 * 检索接口
 */
public interface SearchServiceV2 {

    /**
     * 执行检索并记录用户检索日志。
     */
    SearchVo search(SearchRequest request);

    /**
     * 执行快照分页检索，不重复写入检索日志。
     */
    SearchVo searchForSnapshot(SearchRequest request);
}
