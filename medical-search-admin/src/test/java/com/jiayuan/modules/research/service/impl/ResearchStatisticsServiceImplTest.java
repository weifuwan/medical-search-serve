package com.jiayuan.modules.research.service.impl;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.research.component.ResearchStatisticsEsComponent;
import com.jiayuan.modules.research.dto.EmpiOperationsSummaryDTO;
import com.jiayuan.modules.research.provider.EmpiOperationsSummaryProvider;
import com.jiayuan.modules.research.provider.impl.MockEmpiOperationsSummaryProvider;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import com.jiayuan.modules.research.dto.ResearchStatisticsSummaryRequest;
import com.jiayuan.modules.template.service.TableFieldService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ResearchStatisticsServiceImplTest {

    private ResearchStatisticsEsComponent esComponent;
    private TableFieldService tableFieldService;
    private EmpiOperationsSummaryProvider empiOperationsSummaryProvider;
    private ResearchStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        esComponent = mock(ResearchStatisticsEsComponent.class);
        tableFieldService = mock(TableFieldService.class);
        empiOperationsSummaryProvider = mock(EmpiOperationsSummaryProvider.class);
        service = new ResearchStatisticsServiceImpl(esComponent, tableFieldService, empiOperationsSummaryProvider);
    }

    @Test
    void rejectsUnsupportedInterval() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setInterval("quarter");

        assertThrows(BizException.class, () -> service.visitTrend(request));
        verifyNoInteractions(esComponent);
    }

    @Test
    void rejectsInvalidDateRange() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setStartDate("2026-11-28");
        request.setEndDate("2026-11-01");

        assertThrows(BizException.class, () -> service.visitTrend(request));
        verifyNoInteractions(esComponent);
    }

    @Test
    void empiOperationsUsesProviderInsteadOfElasticsearch() {
        ResearchStatisticsSummaryRequest request = new ResearchStatisticsSummaryRequest();
        request.setStartDate("2026-11-01");
        request.setEndDate("2026-11-30");

        EmpiOperationsSummaryDTO expected = new EmpiOperationsSummaryDTO();
        expected.setNewMasterPatients(1268L);
        expected.setMergedPatients(92L);
        expected.setSplitPatients(14L);
        expected.setDeduplicatedRecords(157L);
        when(empiOperationsSummaryProvider.getSummary(request)).thenReturn(expected);

        assertSame(expected, service.empiOperations(request));
        verify(empiOperationsSummaryProvider).getSummary(request);
        verifyNoInteractions(esComponent);
    }

    @Test
    void mockEmpiProviderReturnsDashboardDemoValues() {
        EmpiOperationsSummaryDTO result =
                new MockEmpiOperationsSummaryProvider().getSummary(new ResearchStatisticsSummaryRequest());

        assertEquals(1268L, result.getNewMasterPatients());
        assertEquals(92L, result.getMergedPatients());
        assertEquals(14L, result.getSplitPatients());
        assertEquals(157L, result.getDeduplicatedRecords());
    }

    @Test
    void summaryEndpointsOnlyUseDateRangeAndDoNotRequireTrendParameters() {
        ResearchStatisticsSummaryRequest request = new ResearchStatisticsSummaryRequest();
        request.setStartDate("2026-11-01");
        request.setEndDate("2026-11-30");

        service.empiOperations(request);

//        verify(esComponent).empiOperations(request);
    }

    @Test
    void summaryEndpointsRejectInvalidDateRange() {
        ResearchStatisticsSummaryRequest request = new ResearchStatisticsSummaryRequest();
        request.setStartDate("2026-11-30");
        request.setEndDate("2026-11-01");

        assertThrows(BizException.class, () -> service.outpatientSummary(request));
        verifyNoInteractions(esComponent);
    }

    @Test
    void rejectsInvalidTopSize() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setTopSize(100);

        assertThrows(BizException.class, () -> service.patientProfile(request));
        verifyNoInteractions(esComponent);
    }
}