package com.bory.hrm.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.YearMonth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.EmployeeNoSequence;
import com.bory.hrm.person.mapper.EmployeeNoSequenceMapper;

@ExtendWith(MockitoExtension.class)
class NoSequenceServiceTest {

    @Mock EmployeeNoSequenceMapper sequenceMapper;
    @InjectMocks NoSequenceService service;

    private EmployeeNoSequence row(String type, String period, String prefix, long current, int width) {
        EmployeeNoSequence row = new EmployeeNoSequence();
        row.setId(1L);
        row.setNumberType(type);
        row.setNumberPeriod(period);
        row.setNumberPrefix(prefix);
        row.setCurrentValue(current);
        row.setNumberWidth(width);
        return row;
    }

    @Test
    void nextNoAt_employee_shouldFormatYearMonthAndThreeDigitSerial() {
        EmployeeNoSequence row = row("EMPLOYEE", "202612", "", 41L, 3);
        when(sequenceMapper.lockByTypeAndPeriod("EMPLOYEE", "202612")).thenReturn(row);
        when(sequenceMapper.bumpValue("EMPLOYEE", "202612")).thenReturn(1);

        assertEquals("202612042", service.nextNoAt("EMPLOYEE", YearMonth.of(2026, 12)));
        verify(sequenceMapper).bumpValue("EMPLOYEE", "202612");
    }

    @Test
    void nextNoAt_labor_contract_mom_shouldUseCategoryPrefixes() {
        when(sequenceMapper.lockByTypeAndPeriod("LABOR", "202612"))
                .thenReturn(row("LABOR", "202612", "L", 99L, 3));
        when(sequenceMapper.bumpValue("LABOR", "202612")).thenReturn(1);
        when(sequenceMapper.lockByTypeAndPeriod("CONTRACT", "202612"))
                .thenReturn(row("CONTRACT", "202612", "H", 0L, 3));
        when(sequenceMapper.bumpValue("CONTRACT", "202612")).thenReturn(1);
        when(sequenceMapper.lockByTypeAndPeriod("MOM", "202612"))
                .thenReturn(row("MOM", "202612", "X", 5L, 3));
        when(sequenceMapper.bumpValue("MOM", "202612")).thenReturn(1);

        assertEquals("L202612100", service.nextNoAt("LABOR", YearMonth.of(2026, 12)));
        assertEquals("H202612001", service.nextNoAt("CONTRACT", YearMonth.of(2026, 12)));
        assertEquals("X202612006", service.nextNoAt("MOM", YearMonth.of(2026, 12)));
    }

    @Test
    void nextNoAt_employeeLazyCreate_shouldInsertThreeDigitPeriodRow() {
        EmployeeNoSequence created = row("EMPLOYEE", "202612", "", 0L, 3);
        when(sequenceMapper.lockByTypeAndPeriod("EMPLOYEE", "202612")).thenReturn(null, created);
        when(sequenceMapper.insertDefault(any(Long.class), eq("EMPLOYEE"), eq("202612"), eq(""), eq(3)))
                .thenReturn(1);
        when(sequenceMapper.bumpValue("EMPLOYEE", "202612")).thenReturn(1);

        assertEquals("202612001", service.nextNoAt("EMPLOYEE", YearMonth.of(2026, 12)));
        verify(sequenceMapper).insertDefault(any(Long.class), eq("EMPLOYEE"), eq("202612"), eq(""), eq(3));
        verify(sequenceMapper).bumpValue("EMPLOYEE", "202612");
    }

    @Test
    void nextNoAt_employmentType_shouldKeepEMPrefixAndSixDigitWithoutPeriod() {
        when(sequenceMapper.insertDefault(any(Long.class), eq("EMPLOYMENT"), eq(""), eq("EM"), eq(6)))
                .thenReturn(1);
        EmployeeNoSequence created = row("EMPLOYMENT", "", "EM", 0L, 6);
        when(sequenceMapper.lockByTypeAndPeriod("EMPLOYMENT", "")).thenReturn(null, created);
        when(sequenceMapper.bumpValue("EMPLOYMENT", "")).thenReturn(1);

        assertEquals("EM000001", service.nextNoAt("EMPLOYMENT", YearMonth.of(2026, 12)));
        verify(sequenceMapper).insertDefault(any(Long.class), eq("EMPLOYMENT"), eq(""), eq("EM"), eq(6));
        verify(sequenceMapper).bumpValue("EMPLOYMENT", "");
    }

    @Test
    void nextNoAt_shouldResetSerialWhenPeriodChanges() {
        when(sequenceMapper.lockByTypeAndPeriod("MOM", "202612"))
                .thenReturn(row("MOM", "202612", "X", 8L, 3));
        when(sequenceMapper.bumpValue("MOM", "202612")).thenReturn(1);
        when(sequenceMapper.lockByTypeAndPeriod("MOM", "202701"))
                .thenReturn(row("MOM", "202701", "X", 0L, 3));
        when(sequenceMapper.bumpValue("MOM", "202701")).thenReturn(1);

        assertEquals("X202612009", service.nextNoAt("MOM", YearMonth.of(2026, 12)));
        assertEquals("X202701001", service.nextNoAt("MOM", YearMonth.of(2027, 1)));
    }

    @Test
    void nextNo_invalidType_shouldReject() {
        assertThrows(ServiceException.class, () -> service.nextNo("BOGUS"));
        verifyNoInteractions(sequenceMapper);
    }

    @Test
    void nextNoAt_whenSecondLockStillNull_shouldReject() {
        when(sequenceMapper.insertDefault(any(Long.class), eq("LABOR"), eq("202612"), eq("L"), eq(3)))
                .thenReturn(1);
        when(sequenceMapper.lockByTypeAndPeriod("LABOR", "202612")).thenReturn(null, null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.nextNoAt("LABOR", YearMonth.of(2026, 12)));
        assertTrue(ex.getMessage().contains("序列"));
        verify(sequenceMapper, never()).bumpValue(anyString(), anyString());
    }
}
