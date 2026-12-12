package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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

    // ---------- BORY-12-0190：HOLD 搬出的冻结一致性校验 ----------

    @Test
    void holdReleaseRejectsNonNumericEventKeyWithoutQuerying()
    {
        // 旁路调用方（导入工具/MES 处置）给出的动作标识不是发件箱事件号：直接拒，不摸库
        ServiceException ex = assertThrows(ServiceException.class,
                () -> guard.assertHoldReleaseAuthorized(3001L, "QH-2026-009", "RELEASE", new BigDecimal("10")));

        assertTrue(ex.getMessage().contains("不是质量冻结释放事件号"), ex.getMessage());
        assertTrue(ex.getMessage().contains("QH-2026-009"), ex.getMessage());
        verify(holdGuardMapper, never()).countReleaseEventBacked(any(), any(), any());
    }

    @Test
    void holdReleaseRejectsWhenEventNotBackedByHoldRelease()
    {
        // 事件号存在但不是该冻结单的 QUALITY_RELEASE（如拿 HOLD/INSPECTION 事件凑数）同样拒绝
        when(holdGuardMapper.countReleaseEventBacked(eq(3001L), eq("QH-2026-009"), eq(88L))).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> guard.assertHoldReleaseAuthorized(3001L, "QH-2026-009", "88", new BigDecimal("10")));

        assertTrue(ex.getMessage().contains("不存在或不是该冻结单的 QUALITY_RELEASE"), ex.getMessage());
        verify(holdGuardMapper, never()).sumAppliedHoldReleaseQty(any());
    }

    @Test
    void holdReleaseRejectsCumulativeQtyOverAuthorizedQuota()
    {
        // 冻结单核准口径 30、历史已搬出 20：本次 20 使累计 40 超限——堵住同一释放事件反复套用
        when(holdGuardMapper.countReleaseEventBacked(eq(3001L), eq("QH-2026-009"), eq(88L))).thenReturn(1L);
        when(holdGuardMapper.selectReleaseAuthorizedQty(3001L, "QH-2026-009")).thenReturn(new BigDecimal("30"));
        when(holdGuardMapper.sumAppliedHoldReleaseQty("QH-2026-009")).thenReturn(new BigDecimal("20"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> guard.assertHoldReleaseAuthorized(3001L, "QH-2026-009", "88", new BigDecimal("20")));

        assertTrue(ex.getMessage().contains("超过核准释放量"), ex.getMessage());
        assertTrue(ex.getMessage().contains("本次搬运 20"), ex.getMessage());
    }

    @Test
    void holdReleasePassesWithinPartialReleaseQuota()
    {
        // PARTIAL_RELEASE 只认已核准释放量：released=30，历史 0 + 本次 30 → 放行
        when(holdGuardMapper.countReleaseEventBacked(eq(3001L), eq("QH-2026-009"), eq(88L))).thenReturn(1L);
        when(holdGuardMapper.selectReleaseAuthorizedQty(3001L, "QH-2026-009")).thenReturn(new BigDecimal("30"));
        when(holdGuardMapper.sumAppliedHoldReleaseQty("QH-2026-009")).thenReturn(BigDecimal.ZERO);

        assertDoesNotThrow(() -> guard.assertHoldReleaseAuthorized(3001L, "QH-2026-009", "88", new BigDecimal("30")));
    }

    @Test
    void cancelledHoldAuthorizesRemainingFrozenQty()
    {
        // CANCELLED 终态整单核准：hold_qty=100、released=30，历史已搬 30，取消事件再搬 70 → 放行
        when(holdGuardMapper.countReleaseEventBacked(eq(3001L), eq("QH-2026-009"), eq(90L))).thenReturn(1L);
        when(holdGuardMapper.selectReleaseAuthorizedQty(3001L, "QH-2026-009")).thenReturn(new BigDecimal("100"));
        when(holdGuardMapper.sumAppliedHoldReleaseQty("QH-2026-009")).thenReturn(new BigDecimal("30"));

        assertDoesNotThrow(() -> guard.assertHoldReleaseAuthorized(3001L, "QH-2026-009", "90", new BigDecimal("70")));
    }
}
