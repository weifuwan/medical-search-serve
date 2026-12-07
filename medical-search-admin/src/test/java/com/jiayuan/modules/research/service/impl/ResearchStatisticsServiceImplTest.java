package com.jiayuan.modules.research.service.impl;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.research.component.ResearchStatisticsEsComponent;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import com.jiayuan.modules.template.service.TableFieldService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ResearchStatisticsServiceImplTest {

    private ResearchStatisticsEsComponent esComponent;
    private TableFieldService tableFieldService;
    private ResearchStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        esComponent = mock(ResearchStatisticsEsComponent.class);
        tableFieldService = mock(TableFieldService.class);
        service = new ResearchStatisticsServiceImpl(esComponent, tableFieldService);
    }

    @Test
    void totalPatientsUsesPatientStatisticsWithDateRange() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setStartDate("2026-11-01");
        request.setEndDate("2026-11-30");
        when(esComponent.totalPatients(request)).thenReturn(128L);

        assertEquals(128L, service.totalPatients(request));
        verify(esComponent).totalPatients(request);
    }

    @Test
    void totalCasesUsesVisitStatisticsWithDateRange() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setStartDate("2026-11-01");
        request.setEndDate("2026-11-30");
        when(esComponent.totalCases(request)).thenReturn(256L);

        assertEquals(256L, service.totalCases(request));
        verify(esComponent).totalCases(request);
    }

    @Test
    void dateRangeIsTrimmedBeforeQuery() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setStartDate(" 2026-11-01 ");
        request.setEndDate(" 2026-11-30 ");

        when(esComponent.totalPatients(argThat(value ->
                "2026-11-01".equals(value.getStartDate())
                        && "2026-11-30".equals(value.getEndDate())))).thenReturn(1L);

        assertEquals(1L, service.totalPatients(request));
    }

    @Test
    void rejectsInvalidDateFormat() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setStartDate("2026/11/01");

        assertThrows(BizException.class, () -> service.totalPatients(request));
        verifyNoInteractions(esComponent);
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        ResearchStatisticsRequest request = new ResearchStatisticsRequest();
        request.setStartDate("2026-11-30");
        request.setEndDate("2026-11-01");

        assertThrows(BizException.class, () -> service.totalCases(request));
        verifyNoInteractions(esComponent);
    }

    @Test
    void totalFieldsUsesFieldMetadataCount() {
        when(tableFieldService.countVisibleEffectiveFields()).thenReturn(78L);

        assertEquals(78L, service.totalFields());
        verify(tableFieldService).countVisibleEffectiveFields();
        verifyNoInteractions(esComponent);
    }

    @Test
    void lastUpdateTimeComesFromVisitIndex() {
        when(esComponent.lastUpdateTime()).thenReturn("2026-12-07 10:30:00");

        assertEquals("2026-12-07 10:30:00", service.lastUpdateTime());
        verify(esComponent).lastUpdateTime();
    }

    @Test
    void missingLastUpdateTimeIsReturnedAsNull() {
        when(esComponent.lastUpdateTime()).thenReturn(null);

        assertNull(service.lastUpdateTime());
    }
}
