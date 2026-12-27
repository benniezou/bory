package com.bory.sop.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.sop.domain.enums.SopVersionEvent;
import com.bory.sop.domain.enums.SopVersionStatus;

/**
 * 七态状态机穷举矩阵测试（规格 §4.2 事件×转换表）：3×11=77 组合逐一断言，
 * 任何一处放宽/收紧都必须改这里——迁移表即契约。
 */
class SopVersionStateMachineTest
{
    /** 期望矩阵：事件 → 允许的源状态集合（与 §4.2 完全一致）。 */
    private static final Map<SopVersionEvent, Set<SopVersionStatus>> EXPECTED = expected();

    private static Map<SopVersionEvent, Set<SopVersionStatus>> expected()
    {
        Map<SopVersionEvent, Set<SopVersionStatus>> m = new EnumMap<>(SopVersionEvent.class);
        m.put(SopVersionEvent.SUBMIT, EnumSet.of(SopVersionStatus.DRAFT));
        m.put(SopVersionEvent.APPROVE, EnumSet.of(SopVersionStatus.REVIEWING));
        m.put(SopVersionEvent.REJECT, EnumSet.of(SopVersionStatus.REVIEWING));
        m.put(SopVersionEvent.RETURN, EnumSet.of(SopVersionStatus.REVIEWING));
        m.put(SopVersionEvent.PUBLISH, EnumSet.of(SopVersionStatus.REVIEWING));
        m.put(SopVersionEvent.SCHEDULE_ARRIVE, EnumSet.of(SopVersionStatus.SCHEDULED));
        m.put(SopVersionEvent.NATURAL_EXPIRE, EnumSet.of(SopVersionStatus.EFFECTIVE));
        m.put(SopVersionEvent.SUSPEND, EnumSet.of(SopVersionStatus.REVIEWING, SopVersionStatus.SCHEDULED,
                SopVersionStatus.EFFECTIVE));
        m.put(SopVersionEvent.RESUME, EnumSet.of(SopVersionStatus.SUSPENDED));
        m.put(SopVersionEvent.SUPERSEDE, EnumSet.of(SopVersionStatus.EFFECTIVE));
        // RETIRED 为终态；EFFECTIVE 不允许直接废止（自裁：先暂停/顶替，避免指针悬空）
        m.put(SopVersionEvent.RETIRE, EnumSet.of(SopVersionStatus.DRAFT, SopVersionStatus.REVIEWING,
                SopVersionStatus.SCHEDULED, SopVersionStatus.SUSPENDED, SopVersionStatus.SUPERSEDED));
        return m;
    }

    @Test
    void exhaustiveMatrix()
    {
        for (SopVersionEvent event : SopVersionEvent.values())
        {
            Set<SopVersionStatus> allowed = EXPECTED.get(event);
            for (SopVersionStatus from : SopVersionStatus.values())
            {
                boolean expectedAllowed = allowed.contains(from);
                assertEquals(expectedAllowed, SopVersionStateMachine.isAllowed(event, from),
                        () -> "事件 " + event + " × 状态 " + from);
                if (expectedAllowed)
                {
                    SopVersionStateMachine.requireAllowed(event, from);
                }
                else
                {
                    assertThrows(ServiceException.class,
                            () -> SopVersionStateMachine.requireAllowed(event, from));
                }
            }
            assertEquals(allowed, SopVersionStateMachine.allowedSources(event),
                    "allowedSources 与转换表不一致: " + event);
        }
    }

    @Test
    void retiredIsTerminalState()
    {
        for (SopVersionEvent event : SopVersionEvent.values())
        {
            assertFalse(SopVersionStateMachine.isAllowed(event, SopVersionStatus.RETIRED),
                    "RETIRED 终态不允许任何事件: " + event);
        }
    }

    @Test
    void i3TransitionsOnlyFromMachineAnchoredStates()
    {
        // I3：SCHEDULED→EFFECTIVE 只从 SCHEDULED；EFFECTIVE→SUPERSEDED 只从 EFFECTIVE
        assertEquals(Set.of(SopVersionStatus.SCHEDULED),
                SopVersionStateMachine.allowedSources(SopVersionEvent.SCHEDULE_ARRIVE));
        assertEquals(Set.of(SopVersionStatus.EFFECTIVE),
                SopVersionStateMachine.allowedSources(SopVersionEvent.SUPERSEDE));
        assertEquals(Set.of(SopVersionStatus.EFFECTIVE),
                SopVersionStateMachine.allowedSources(SopVersionEvent.NATURAL_EXPIRE));
        // 发布只允许 REVIEWING（不存在 DRAFT 直接发布通道）
        assertEquals(Set.of(SopVersionStatus.REVIEWING),
                SopVersionStateMachine.allowedSources(SopVersionEvent.PUBLISH));
    }

    @Test
    void suspendCoversActiveStatesOnly()
    {
        assertTrue(SopVersionStatus.REVIEWING.isActive());
        assertTrue(SopVersionStatus.SCHEDULED.isActive());
        assertTrue(SopVersionStatus.EFFECTIVE.isActive());
        assertFalse(SopVersionStatus.DRAFT.isActive());
        assertEquals(SopVersionStateMachine.allowedSources(SopVersionEvent.SUSPEND).stream()
                .filter(SopVersionStatus::isActive).count(),
                SopVersionStateMachine.allowedSources(SopVersionEvent.SUSPEND).size());
    }
}
