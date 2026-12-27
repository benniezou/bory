package com.bory.sop.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.BoryDomainEventBus;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopReadAck;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopReadAckMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.support.SopConstants;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * T2/T3 幂等测试（§6.2/§6.3）：同分钟重跑无副作用；LIMIT 500 分批直到不足一批。
 */
class SopEffectiveSwitchTest
{
    private SopVersionMapper versionMapper;

    private SopMasterMapper masterMapper;

    private SopReadAckMapper ackMapper;

    private BoryDomainEventBus eventBus;

    private SopEffectiveSwitchServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopReadAck.class);
        versionMapper = mock(SopVersionMapper.class);
        masterMapper = mock(SopMasterMapper.class);
        ackMapper = mock(SopReadAckMapper.class);
        eventBus = mock(BoryDomainEventBus.class);
        service = new SopEffectiveSwitchServiceImpl();
        inject(service, "versionMapper", versionMapper);
        inject(service, "masterMapper", masterMapper);
        inject(service, "ackMapper", ackMapper);
        inject(service, "eventBus", eventBus);
    }

    @Test
    void dueScheduledPromotedSupersededOldAndPointerMoved()
    {
        SopVersion candidate = scheduled(1L, 50L);
        when(versionMapper.selectDueScheduled(any(Date.class), eq(SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE)))
                .thenReturn(List.of(candidate));
        when(masterMapper.selectForUpdate(50L)).thenReturn(new SopMaster());
        when(versionMapper.promoteScheduled(eq(1L), any(Date.class))).thenReturn(1);
        when(masterMapper.updateEffectivePointer(50L, 1L)).thenReturn(1);

        int switched = service.switchDueScheduled();

        assertEquals(1, switched);
        // 同 T1 步骤 8 语义：先顶替原 EFFECTIVE 再切指针
        verify(versionMapper).supersedeOnPublish(eq(50L), eq(1L), any(Date.class));
        verify(masterMapper).updateEffectivePointer(50L, 1L);
    }

    @Test
    void rerunSameMinuteHasNoSideEffects()
    {
        // 第二轮：SQL 源状态守卫已翻完 → 候选为空 / 守卫更新 0 行，两条路径都必须空操作
        when(versionMapper.selectDueScheduled(any(Date.class), eq(SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE)))
                .thenReturn(List.of());
        when(versionMapper.selectNaturalExpired(any(Date.class), eq(SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE)))
                .thenReturn(List.of());

        assertEquals(0, service.switchDueScheduled());
        assertEquals(0, service.expireNaturalVersions());
        verify(masterMapper, never()).updateEffectivePointer(any(), any());
        verify(versionMapper, never()).promoteScheduled(any(), any());
        verify(versionMapper, never()).markNaturalExpired(any(), any());
    }

    @Test
    void promotedRaceGuardSkipsPointerWhenGuardUpdateZero()
    {
        // 并发下 promote 守卫返回 0（已被其它执行翻走）：不得动指针
        when(versionMapper.selectDueScheduled(any(Date.class), eq(SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE)))
                .thenReturn(List.of(scheduled(1L, 50L)));
        when(masterMapper.selectForUpdate(50L)).thenReturn(new SopMaster());
        when(versionMapper.promoteScheduled(eq(1L), any(Date.class))).thenReturn(0);

        assertEquals(0, service.switchDueScheduled());
        verify(masterMapper, never()).updateEffectivePointer(any(), any());
    }

    @Test
    void naturalExpireClearsPointerAndCounts()
    {
        SopVersion expired = new SopVersion();
        expired.setId(2L);
        expired.setSopId(50L);
        expired.setVersionStatus("EFFECTIVE");
        when(versionMapper.selectNaturalExpired(any(Date.class), eq(SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE)))
                .thenReturn(List.of(expired));
        when(versionMapper.markNaturalExpired(eq(2L), any(Date.class))).thenReturn(1);
        SopMaster master = new SopMaster();
        master.setId(50L);
        master.setCurrentEffectiveVersionId(2L);
        when(masterMapper.selectById(50L)).thenReturn(master);
        when(masterMapper.updateEffectivePointer(50L, null)).thenReturn(1);

        assertEquals(1, service.expireNaturalVersions());
        verify(masterMapper).updateEffectivePointer(50L, null);
    }

    @Test
    void ackExpireLoopsInBatchesOf500()
    {
        when(ackMapper.expireBatch(eq(9L), eq(SopConstants.ACK_EXPIRE_SUPERSEDED), any(Date.class),
                eq(SopConstants.ACK_EXPIRE_BATCH_SIZE)))
                .thenReturn(SopConstants.ACK_EXPIRE_BATCH_SIZE, 3);

        int total = service.consumeAckExpire(9L, SopConstants.ACK_EXPIRE_SUPERSEDED);

        assertEquals(503, total);
        verify(ackMapper, org.mockito.Mockito.times(2))
                .expireBatch(eq(9L), eq(SopConstants.ACK_EXPIRE_SUPERSEDED), any(Date.class),
                        eq(SopConstants.ACK_EXPIRE_BATCH_SIZE));
    }

    @Test
    void sweepRoutesReasonByVersionStatus()
    {
        when(ackMapper.selectVersionsNeedingAckExpire(SopConstants.EFFECTIVE_SWITCH_BATCH_SIZE))
                .thenReturn(List.of(11L));
        SopVersion suspended = new SopVersion();
        suspended.setId(11L);
        suspended.setVersionStatus("SUSPENDED");
        when(versionMapper.selectById(11L)).thenReturn(suspended);
        when(ackMapper.expireBatch(eq(11L), eq(SopConstants.ACK_EXPIRE_SUSPENDED), any(Date.class),
                eq(SopConstants.ACK_EXPIRE_BATCH_SIZE))).thenReturn(5);

        assertEquals(1, service.sweepStaleAcks());
        verify(ackMapper).expireBatch(eq(11L), eq(SopConstants.ACK_EXPIRE_SUSPENDED), any(Date.class),
                eq(SopConstants.ACK_EXPIRE_BATCH_SIZE));
    }

    private static SopVersion scheduled(Long id, Long sopId)
    {
        SopVersion v = new SopVersion();
        v.setId(id);
        v.setSopId(sopId);
        v.setVersionStatus("SCHEDULED");
        v.setEffectiveTime(new Date(System.currentTimeMillis() - 1000L));
        return v;
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
