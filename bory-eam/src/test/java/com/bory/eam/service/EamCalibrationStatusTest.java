package com.bory.eam.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.bory.eam.service.impl.EamCalibrationRecordServiceImpl;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * 校准状态边界纯单测：EXPIRED / EXPIRING_SOON / VALID。
 *
 * @author bory
 * @date 2026-12-05
 */
class EamCalibrationStatusTest
{
    private final EamCalibrationRecordServiceImpl service = new EamCalibrationRecordServiceImpl();
    private final LocalDate today = LocalDate.of(2026, 12, 5);

    @Test
    void status_boundaries()
    {
        assertEquals("EXPIRED", service.resolveStatus(today.minusDays(1), today));
        assertEquals("EXPIRING_SOON", service.resolveStatus(today, today));
        assertEquals("EXPIRING_SOON", service.resolveStatus(today.plusDays(30), today));
        assertEquals("VALID", service.resolveStatus(today.plusDays(31), today));
    }

    @Test
    void status_nullNextDate_treatedAsValid()
    {
        assertEquals("VALID", service.resolveStatus(null, today));
    }
}
