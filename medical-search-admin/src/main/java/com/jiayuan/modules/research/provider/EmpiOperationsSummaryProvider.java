package com.jiayuan.modules.research.provider;

import com.jiayuan.modules.research.dto.EmpiOperationsSummaryDTO;
import com.jiayuan.modules.research.dto.ResearchStatisticsSummaryRequest;

/**
 * EMPI 业务统计数据提供接口。
 *
 * <p>科研数据中心只依赖该接口，不直接依赖 EMPI 第三方系统或其数据协议。
 * 当前由模拟实现提供数据，后续接入第三方系统时新增对应实现即可。</p>
 */
public interface EmpiOperationsSummaryProvider {

    /**
     * 获取 EMPI 患者操作统计汇总。
     *
     * @param request 统计日期范围
     * @return EMPI 患者操作统计汇总
     */
    EmpiOperationsSummaryDTO getSummary(ResearchStatisticsSummaryRequest request);
}
