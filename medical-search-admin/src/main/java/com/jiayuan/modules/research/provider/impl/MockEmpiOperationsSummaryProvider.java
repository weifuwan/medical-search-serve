package com.jiayuan.modules.research.provider.impl;

import com.jiayuan.modules.research.dto.EmpiOperationsSummaryDTO;
import com.jiayuan.modules.research.dto.ResearchStatisticsSummaryRequest;
import com.jiayuan.modules.research.provider.EmpiOperationsSummaryProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * EMPI 统计模拟数据提供器。
 *
 * <p>用于第三方 EMPI 接口接入前的页面联调，返回固定演示数据，不访问 ES。
 * 后续第三方实现通过 research.empi.provider=third-party 切换。</p>
 */
@Component
@ConditionalOnProperty(
        prefix = "research.empi",
        name = "provider",
        havingValue = "mock",
        matchIfMissing = true
)
public class MockEmpiOperationsSummaryProvider implements EmpiOperationsSummaryProvider {

    private static final long NEW_MASTER_PATIENTS = 1268L;
    private static final long MERGED_PATIENTS = 92L;
    private static final long SPLIT_PATIENTS = 14L;
    private static final long DEDUPLICATED_RECORDS = 157L;

    /**
     * 返回固定的 EMPI 演示统计数据。
     *
     * <p>当前模拟阶段不根据日期范围变化；接入第三方系统后由真实数据源解释日期范围。</p>
     */
    @Override
    public EmpiOperationsSummaryDTO getSummary(ResearchStatisticsSummaryRequest request) {
        EmpiOperationsSummaryDTO result = new EmpiOperationsSummaryDTO();
        result.setNewMasterPatients(NEW_MASTER_PATIENTS);
        result.setMergedPatients(MERGED_PATIENTS);
        result.setSplitPatients(SPLIT_PATIENTS);
        result.setDeduplicatedRecords(DEDUPLICATED_RECORDS);
        return result;
    }
}
