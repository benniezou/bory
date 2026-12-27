package com.bory.sop.support;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.sop.domain.enums.SopVersionEvent;
import com.bory.sop.domain.enums.SopVersionStatus;

/**
 * 版本状态机转换矩阵（规格 §4.2 事件×转换表，全部后端校验，前端隐藏不构成安全控制）。
 * <p>I3 落点：{@link SopVersionEvent#PUBLISH}/{@link SopVersionEvent#SUPERSEDE}/
 * {@link SopVersionEvent#SCHEDULE_ARRIVE}/{@link SopVersionEvent#NATURAL_EXPIRE} 只允许
 * 发布事务（T1）与定时任务（T2）触发；不存在任何通用状态 UPDATE 接口。</p>
 */
public final class SopVersionStateMachine
{
    private static final Map<SopVersionEvent, Set<SopVersionStatus>> ALLOWED_FROM = allowedFrom();

    private SopVersionStateMachine()
    {
    }

    private static Map<SopVersionEvent, Set<SopVersionStatus>> allowedFrom()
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
        // 废止：DRAFT/…/SUPERSEDED→RETIRED（EFFECTIVE 须先暂停或被顶替，自裁口径见交付报告）
        m.put(SopVersionEvent.RETIRE, EnumSet.of(SopVersionStatus.DRAFT, SopVersionStatus.REVIEWING,
                SopVersionStatus.SCHEDULED, SopVersionStatus.SUSPENDED, SopVersionStatus.SUPERSEDED));
        return Collections.unmodifiableMap(m);
    }

    /** 该事件在当前状态下是否允许。 */
    public static boolean isAllowed(SopVersionEvent event, SopVersionStatus from)
    {
        return ALLOWED_FROM.getOrDefault(event, EnumSet.noneOf(SopVersionStatus.class)).contains(from);
    }

    /** 允许的源状态集合（测试穷举用）。 */
    public static Set<SopVersionStatus> allowedSources(SopVersionEvent event)
    {
        return ALLOWED_FROM.getOrDefault(event, EnumSet.noneOf(SopVersionStatus.class));
    }

    /** 守卫：不允许则抛业务异常（消息含事件与当前状态，便于审计回放）。 */
    public static void requireAllowed(SopVersionEvent event, SopVersionStatus from)
    {
        if (!isAllowed(event, from))
        {
            throw new ServiceException("版本状态机拒绝：事件 " + event.name() + " 不允许从状态 "
                    + (from == null ? "UNKNOWN" : from.name()) + " 触发");
        }
    }
}
