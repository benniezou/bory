package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.mapper.QmHoldGuardMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 质量冻结防御闸门单测（BORY-12-0189 复测口径）：用 mock 构造活动冻结行
 * （selectActiveHoldNos 返回冻结单号即命中场景），验证命中即拒、无冻结放行，
 * 以及报错文案与所在通道动作对齐——预占/出库口径为"禁止预占或出库"，
 * 处置通道（盘亏核销/入库红冲/出库红冲）按传入 action 输出，不得错报动作。
 * 纯 Mockito，不启 Spring 上下文。
 */
@ExtendWith(MockitoExtension.class)
class InventoryFreezeGuardTest
{
    private static final Long MATERIAL_ID = 6101L;
    private static final String MATERIAL_CODE = "MAT-HOLD-1";
    private static final String BATCH_NO = "LOT-H-1";
    private static final Long WAREHOUSE_ID = 100L;
    private static final Long LOCATION_ID = 111L;

    @Mock
    private QmHoldGuardMapper holdGuardMapper;

    @InjectMocks
    private InventoryFreezeGuard guard;

    @Test
    void activeHoldBlocksDefaultChannelWithReservationOutboundWording()
    {
        when(holdGuardMapper.selectActiveHoldNos(eq(MATERIAL_ID), eq(BATCH_NO), eq(WAREHOUSE_ID), eq(LOCATION_ID)))
                .thenReturn(List.of("QH-2026-001", "QH-2026-002"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> guard.assertNotHeld(MATERIAL_ID, MATERIAL_CODE, BATCH_NO, WAREHOUSE_ID, LOCATION_ID));

        assertTrue(ex.getMessage().contains("存在生效中的质量冻结"), ex.getMessage());
        assertTrue(ex.getMessage().contains("QH-2026-001、QH-2026-002"), ex.getMessage());
        assertTrue(ex.getMessage().contains("禁止预占或出库"), ex.getMessage());
    }

    @Test
    void activeHoldBlocksDisposalChannelWithActionAlignedWording()
    {
        when(holdGuardMapper.selectActiveHoldNos(eq(MATERIAL_ID), eq(BATCH_NO), eq(WAREHOUSE_ID), eq(LOCATION_ID)))
                .thenReturn(List.of("QH-2026-003"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> guard.assertNotHeld(MATERIAL_ID, MATERIAL_CODE, BATCH_NO, WAREHOUSE_ID, LOCATION_ID,
                        "入库红冲"));

        assertTrue(ex.getMessage().contains("QH-2026-003"), ex.getMessage());
        assertTrue(ex.getMessage().contains("禁止入库红冲"), ex.getMessage());
        // 处置通道报错不得沿用"预占或出库"文案（0189 文案对齐要求）
        assertTrue(!ex.getMessage().contains("禁止预占或出库"), ex.getMessage());
    }

    @Test
    void noActiveHoldPassesQuietly()
    {
        when(holdGuardMapper.selectActiveHoldNos(any(), any(), any(), any())).thenReturn(List.of());

        assertDoesNotThrow(() -> guard.assertNotHeld(MATERIAL_ID, MATERIAL_CODE, BATCH_NO, WAREHOUSE_ID, LOCATION_ID));
    }

    @Test
    void nullMaterialSkipsQueryEntirely()
    {
        assertDoesNotThrow(() -> guard.assertNotHeld(null, MATERIAL_CODE, BATCH_NO, WAREHOUSE_ID, LOCATION_ID));
        verify(holdGuardMapper, never()).selectActiveHoldNos(any(), any(), any(), any());
    }
}
