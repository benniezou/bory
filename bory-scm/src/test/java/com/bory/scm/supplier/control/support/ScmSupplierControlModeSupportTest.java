package com.bory.scm.supplier.control.support;

import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlMode;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.system.service.IConfigService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * N-226-05 G-05a 配置开关单测：缺失/非法/读取异常三分支一律降级 OBSERVE，
 * gate 对守卫异常返回 null 决策并落回旧闸门，ENFORCE 阻断面仅 BLOCKED / MAPPING_MISSING。
 */
class ScmSupplierControlModeSupportTest
{
    private IConfigService configService;

    private ScmSupplierControlModeSupport support;

    private IScmSupplierControlGuard guard;

    private void setUpWithConfig(String value)
    {
        configService = mock(IConfigService.class);
        support = new ScmSupplierControlModeSupport(configService);
        guard = mock(IScmSupplierControlGuard.class);
        when(configService.selectConfigByKey(ScmSupplierControlModeSupport.CONFIG_KEY)).thenReturn(value);
    }

    // ==== resolveMode 降级路径 ====

    @Test
    void missingConfigDefaultsObserve()
    {
        setUpWithConfig(null);
        assertSame(ScmSupplierControlMode.OBSERVE, support.resolveMode());
        setUpWithConfig("   ");
        assertSame(ScmSupplierControlMode.OBSERVE, support.resolveMode());
    }

    @Test
    void illegalConfigDegradesObserve()
    {
        setUpWithConfig("force");
        assertSame(ScmSupplierControlMode.OBSERVE, support.resolveMode());
        setUpWithConfig("ENFORCE!");
        assertSame(ScmSupplierControlMode.OBSERVE, support.resolveMode());
    }

    @Test
    void configReadFailureDegradesObserve()
    {
        configService = mock(IConfigService.class);
        support = new ScmSupplierControlModeSupport(configService);
        when(configService.selectConfigByKey(any())).thenThrow(new IllegalStateException("db exploded"));
        assertSame(ScmSupplierControlMode.OBSERVE, support.resolveMode());
    }

    @Test
    void exactValuesCaseAndSpaceInsensitive()
    {
        setUpWithConfig(" enforce ");
        assertSame(ScmSupplierControlMode.ENFORCE, support.resolveMode());
        setUpWithConfig("observe");
        assertSame(ScmSupplierControlMode.OBSERVE, support.resolveMode());
    }

    @Test
    void enumFromRawNeverInfersEnforce()
    {
        assertSame(ScmSupplierControlMode.OBSERVE, ScmSupplierControlMode.fromRaw(null));
        assertSame(ScmSupplierControlMode.OBSERVE, ScmSupplierControlMode.fromRaw(""));
        assertSame(ScmSupplierControlMode.OBSERVE, ScmSupplierControlMode.fromRaw("BLOCK"));
        assertSame(ScmSupplierControlMode.ENFORCE, ScmSupplierControlMode.fromRaw("ENFORCE"));
    }

    // ==== gate 决策与降级 ====

    @Test
    void guardFailureYieldsNullResultAndNeverThrows()
    {
        setUpWithConfig("ENFORCE");
        when(guard.decide(anyLong(), any())).thenThrow(new IllegalStateException("mapper exploded"));
        ScmSupplierControlModeSupport.Gate gate =
                assertDoesNotThrow(() -> support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t"));
        assertNull(gate.result());
        assertFalse(gate.enforceBlocked(), "守卫异常不得阻断业务");
        assertFalse(gate.skipLegacyStatus(), "守卫异常不得跳过旧闸门");
    }

    @Test
    void nullGuardDegradesWithoutBlocking()
    {
        setUpWithConfig("ENFORCE");
        ScmSupplierControlModeSupport.Gate gate =
                assertDoesNotThrow(() -> support.gate(null, 9L, ScmSupplierControlBizType.OUTSOURCE, "t"));
        assertNull(gate.result());
        assertFalse(gate.enforceBlocked());
    }

    @Test
    void observeModeNeverBlocksAnyDecision()
    {
        setUpWithConfig(null);
        for (ScmSupplierControlDecision decision : ScmSupplierControlDecision.values())
        {
            when(guard.decide(anyLong(), any())).thenReturn(ScmSupplierControlResult.of(decision, "r"));
            ScmSupplierControlModeSupport.Gate gate =
                    support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t");
            assertSame(ScmSupplierControlMode.OBSERVE, gate.mode());
            assertFalse(gate.enforceBlocked(), decision + " 在 OBSERVE 不得阻断");
            assertFalse(gate.skipLegacyStatus(), decision + " 在 OBSERVE 不得跳过旧双检");
        }
    }

    @Test
    void enforceBlocksOnlyBlockedAndMissing()
    {
        setUpWithConfig("ENFORCE");
        when(guard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.BLOCKED, "暂停生效中"));
        assertTrue(support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t").enforceBlocked());

        when(guard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.MAPPING_MISSING, "查无映射"));
        ScmSupplierControlModeSupport.Gate missing =
                support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t");
        assertTrue(missing.enforceBlocked());
        assertTrue(missing.blockReason().contains("查无映射"));

        when(guard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.MAPPING_PENDING, "未核验"));
        assertFalse(support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t").enforceBlocked());

        when(guard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.LEGACY_ONLY));
        assertFalse(support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t").enforceBlocked());

        when(guard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.NOT_BLOCKED));
        assertTrue(support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t").skipLegacyStatus());
    }

    @Test
    void modeSwitchIsPerCallNotCached()
    {
        configService = mock(IConfigService.class);
        support = new ScmSupplierControlModeSupport(configService);
        guard = mock(IScmSupplierControlGuard.class);
        when(guard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.BLOCKED, "暂停"));
        when(configService.selectConfigByKey(ScmSupplierControlModeSupport.CONFIG_KEY)).thenReturn("OBSERVE");
        assertFalse(support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t").enforceBlocked());
        when(configService.selectConfigByKey(ScmSupplierControlModeSupport.CONFIG_KEY)).thenReturn("ENFORCE");
        assertTrue(support.gate(guard, 9L, ScmSupplierControlBizType.PURCHASE, "t").enforceBlocked(),
                "sys_config 动态切换须在后续调用即时生效");
    }
}
