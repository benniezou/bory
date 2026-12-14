package com.bory.hrm.support;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployeeNoSequence;
import com.bory.hrm.person.mapper.HrEmployeeNoSequenceMapper;

@ExtendWith(MockitoExtension.class)
class HrmNoSequenceServiceTest {

    @Mock HrEmployeeNoSequenceMapper sequenceMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks HrmNoSequenceService service;

    @Test
    void nextNo_shouldIncrementAndFormat() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeNoSequence row = new HrEmployeeNoSequence();
        row.setId(1L); row.setCompanyId(1L); row.setNumberType("EMPLOYEE");
        row.setNumberPrefix("E"); row.setCurrentValue(41L); row.setNumberWidth(6);
        when(sequenceMapper.lockByCompanyAndType(1L, "EMPLOYEE")).thenReturn(row);
        when(sequenceMapper.bumpValue(1L, "EMPLOYEE")).thenReturn(1);
        assertEquals("E000042", service.nextNo("EMPLOYEE"));
        verify(sequenceMapper).bumpValue(1L, "EMPLOYEE");
    }

    @Test
    void nextNo_employmentType_shouldUseEMPrefix() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(sequenceMapper.insertDefault(anyLong(), eq(1L), eq("EMPLOYMENT"), eq("EM"))).thenReturn(1);
        when(sequenceMapper.bumpValue(1L, "EMPLOYMENT")).thenReturn(1);
        HrEmployeeNoSequence created = new HrEmployeeNoSequence();
        created.setId(2L); created.setCompanyId(1L); created.setNumberType("EMPLOYMENT");
        created.setNumberPrefix("EM"); created.setCurrentValue(0L); created.setNumberWidth(6);
        when(sequenceMapper.lockByCompanyAndType(1L, "EMPLOYMENT")).thenReturn(null, created);
        assertEquals("EM000001", service.nextNo("EMPLOYMENT"));
    }

    @Test
    void nextNo_invalidType_shouldReject() {
        assertThrows(ServiceException.class, () -> service.nextNo("BOGUS"));
    }

    @Test
    void nextNo_laborType_shouldUseLPrefix() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        HrEmployeeNoSequence row = new HrEmployeeNoSequence();
        row.setId(3L); row.setCompanyId(1L); row.setNumberType("LABOR");
        row.setNumberPrefix("L"); row.setCurrentValue(99L); row.setNumberWidth(6);
        when(sequenceMapper.lockByCompanyAndType(1L, "LABOR")).thenReturn(row);
        when(sequenceMapper.bumpValue(1L, "LABOR")).thenReturn(1);
        assertEquals("L000100", service.nextNo("LABOR"));
    }

    @Test
    void nextNo_whenSecondLockStillNull_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(sequenceMapper.insertDefault(anyLong(), eq(1L), eq("LABOR"), eq("L"))).thenReturn(1);
        when(sequenceMapper.lockByCompanyAndType(1L, "LABOR")).thenReturn(null, null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.nextNo("LABOR"));
        assertTrue(ex.getMessage().contains("序列"));
    }
}
