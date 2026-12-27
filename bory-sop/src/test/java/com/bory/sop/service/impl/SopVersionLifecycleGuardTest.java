package com.bory.sop.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.BoryDomainEventBus;
import com.bory.common.exception.ServiceException;
import com.bory.sop.domain.SopCategory;
import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopReview;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopResumeRequest;
import com.bory.sop.domain.dto.SopRetireRequest;
import com.bory.sop.domain.dto.SopSuspendRequest;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopMediaMapper;
import com.bory.sop.mapper.SopReviewMapper;
import com.bory.sop.mapper.SopStepMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopContentSnapshotService;
import com.bory.sop.service.ISopReviewPolicyService;
import com.bory.sop.service.ISopReviewService;
import com.bory.sop.support.SopConstants;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 版本命令服务守卫测试（I3/§4）：状态机入口拦截 + T1 边界 2（暂停不动指针）
 * + G07 双情形 + RETIRED 不可回。
 */
class SopVersionLifecycleGuardTest
{
    private SopVersionMapper versionMapper;

    private SopMasterMapper masterMapper;

    private SopStepMapper stepMapper;

    private SopMediaMapper mediaMapper;

    private SopReviewMapper reviewMapper;

    private ISopContentSnapshotService snapshotService;

    private ISopReviewPolicyService policyService;

    private ISopReviewService reviewService;

    private BoryDomainEventBus eventBus;

    private SopVersionServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopVersion.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopReview.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopStep.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopMedia.class);
        versionMapper = mock(SopVersionMapper.class);
        masterMapper = mock(SopMasterMapper.class);
        stepMapper = mock(SopStepMapper.class);
        mediaMapper = mock(SopMediaMapper.class);
        reviewMapper = mock(SopReviewMapper.class);
        snapshotService = mock(ISopContentSnapshotService.class);
        policyService = mock(ISopReviewPolicyService.class);
        reviewService = mock(ISopReviewService.class);
        eventBus = mock(BoryDomainEventBus.class);
        service = new SopVersionServiceImpl();
        inject(service, "versionMapper", versionMapper);
        inject(service, "masterMapper", masterMapper);
        inject(service, "stepMapper", stepMapper);
        inject(service, "mediaMapper", mediaMapper);
        inject(service, "reviewMapper", reviewMapper);
        inject(service, "snapshotService", snapshotService);
        inject(service, "policyService", policyService);
        inject(service, "reviewService", reviewService);
        inject(service, "eventBus", eventBus);
    }

    @Test
    void suspendFromDraftRejected()
    {
        when(versionMapper.selectById(1L)).thenReturn(version(1L, "DRAFT"));
        assertThrows(ServiceException.class,
                () -> service.suspend(1L, suspend("紧急修订"), 9L));
    }

    @Test
    void suspendFromEffectiveKeepsPointerAndEmitsEvent()
    {
        when(versionMapper.selectById(1L)).thenReturn(version(1L, "EFFECTIVE"));
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);
        service.suspend(1L, suspend("紧急修订"), 9L);
        // T1 边界 2：暂停绝不触碰主档指针
        verify(masterMapper, never()).updateEffectivePointer(any(), any());
        ArgumentCaptor<com.bory.sop.domain.event.SopVersionLifecycleEvent> event =
                ArgumentCaptor.forClass(com.bory.sop.domain.event.SopVersionLifecycleEvent.class);
        verify(eventBus).publishEvent(event.capture());
        assertEquals(SopConstants.EVENT_VERSION_SUSPENDED, event.getValue().getEventName());
    }

    @Test
    void suspendRequiresReason()
    {
        when(versionMapper.selectById(1L)).thenReturn(version(1L, "EFFECTIVE"));
        assertThrows(ServiceException.class, () -> service.suspend(1L, suspend(null), 9L));
    }

    @Test
    void contentErrorSuspendCannotResume()
    {
        SopVersion v = version(1L, "SUSPENDED");
        v.setSuspendReason("内容错误：参数上限写反");
        when(versionMapper.selectById(1L)).thenReturn(v);
        SopResumeRequest req = new SopResumeRequest();
        req.setNewReviewRoundConfirmed(true);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.resume(1L, req, 9L));
        assertTrue(ex.getMessage().contains("内容错误"));
    }

    @Test
    void resumeWithoutNewRoundConfirmationRejected()
    {
        SopVersion v = version(1L, "SUSPENDED");
        v.setSuspendReason("供应商待确认");
        v.setEffectiveTime(new Date(System.currentTimeMillis() - 3600_000L));
        when(versionMapper.selectById(1L)).thenReturn(v);
        SopResumeRequest req = new SopResumeRequest();
        req.setNewReviewRoundConfirmed(false);
        assertThrows(ServiceException.class, () -> service.resume(1L, req, 9L));
    }

    @Test
    void resumeBackIntoEffectiveWindow()
    {
        SopVersion v = version(1L, "SUSPENDED");
        v.setSuspendReason("外部原因");
        v.setEffectiveTime(new Date(System.currentTimeMillis() - 3600_000L));
        v.setExpireTime(new Date(System.currentTimeMillis() + 3600_000L));
        when(versionMapper.selectById(1L)).thenReturn(v);
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);
        SopMaster master = new SopMaster();
        master.setId(50L);
        master.setCurrentEffectiveVersionId(1L);
        when(masterMapper.selectById(50L)).thenReturn(master);
        SopResumeRequest req = new SopResumeRequest();
        req.setNewReviewRoundConfirmed(true);
        service.resume(1L, req, 9L);
        ArgumentCaptor<SopVersion> patch = ArgumentCaptor.forClass(SopVersion.class);
        verify(versionMapper).updateById(patch.capture());
        assertEquals("EFFECTIVE", patch.getValue().getVersionStatus());
    }

    @Test
    void resumeToScheduledWhenWindowNotArrived()
    {
        SopVersion v = version(1L, "SUSPENDED");
        v.setSuspendReason("外部原因");
        v.setEffectiveTime(new Date(System.currentTimeMillis() + 3600_000L));
        when(versionMapper.selectById(1L)).thenReturn(v);
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);
        SopResumeRequest req = new SopResumeRequest();
        req.setNewReviewRoundConfirmed(true);
        service.resume(1L, req, 9L);
        ArgumentCaptor<SopVersion> patch = ArgumentCaptor.forClass(SopVersion.class);
        verify(versionMapper).updateById(patch.capture());
        assertEquals("SCHEDULED", patch.getValue().getVersionStatus());
    }

    @Test
    void retireFromEffectiveRejected()
    {
        // 自裁：EFFECTIVE 不允许直接废止（避免主档指针悬空），须先暂停或发布顶替
        when(versionMapper.selectById(1L)).thenReturn(version(1L, "EFFECTIVE"));
        assertThrows(ServiceException.class, () -> service.retire(1L, retire("作废"), 9L));
    }

    @Test
    void retiredVersionAllowsNoFurtherTransition()
    {
        when(versionMapper.selectById(1L)).thenReturn(version(1L, "RETIRED"));
        assertThrows(ServiceException.class, () -> service.submit(1L, 9L));
        assertThrows(ServiceException.class, () -> service.suspend(1L, suspend("x"), 9L));
        assertThrows(ServiceException.class, () -> service.retire(1L, retire("x"), 9L));
    }

    @Test
    void versionAttrsUpdateRejectedOutsideDraft()
    {
        when(versionMapper.selectById(1L)).thenReturn(version(1L, "REVIEWING"));
        assertThrows(ServiceException.class,
                () -> service.updateVersionAttrs(1L, new com.bory.sop.domain.dto.SopVersionUpdateRequest(), 9L));
    }

    @Test
    void versionAttrsUpdateOverlaysNonNullFields()
    {
        SopVersion v = version(1L, "DRAFT");
        v.setEffectiveTime(new Date(1000L));
        when(versionMapper.selectById(1L)).thenReturn(v);
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);
        com.bory.sop.domain.dto.SopVersionUpdateRequest req = new com.bory.sop.domain.dto.SopVersionUpdateRequest();
        req.setChangeReason("补生效说明");
        service.updateVersionAttrs(1L, req, 9L);
        ArgumentCaptor<SopVersion> patch = ArgumentCaptor.forClass(SopVersion.class);
        // 属性 patch 一次 + touchVersion 审计刷新一次
        verify(versionMapper, org.mockito.Mockito.times(2)).updateById(patch.capture());
        SopVersion attrs = patch.getAllValues().get(0);
        assertEquals("补生效说明", attrs.getChangeReason());
        org.junit.jupiter.api.Assertions.assertNull(attrs.getEffectiveTime());
        org.junit.jupiter.api.Assertions.assertNull(attrs.getExpireTime());
    }

    @Test
    void versionAttrsUpdateRejectsExpireNotAfterEffective()
    {
        SopVersion v = version(1L, "DRAFT");
        v.setEffectiveTime(new Date(2000L));
        when(versionMapper.selectById(1L)).thenReturn(v);
        com.bory.sop.domain.dto.SopVersionUpdateRequest req = new com.bory.sop.domain.dto.SopVersionUpdateRequest();
        req.setExpireTime(new Date(1000L));
        assertThrows(ServiceException.class, () -> service.updateVersionAttrs(1L, req, 9L));
        verify(versionMapper, never()).updateById(any(SopVersion.class));
    }

    @Test
    void submitRequiresEffectiveTime()
    {
        SopVersion v = version(1L, "DRAFT");
        v.setEffectiveTime(null);
        when(versionMapper.selectById(1L)).thenReturn(v);
        when(stepMapper.selectList(any())).thenReturn(List.of(step()));
        assertThrows(ServiceException.class, () -> service.submit(1L, 9L));
    }

    @Test
    void submitFreezesSnapshotAndPolicyAndMovesToReviewing()
    {
        SopVersion v = version(1L, "DRAFT");
        v.setSopId(50L);
        v.setEffectiveTime(new Date());
        when(versionMapper.selectById(1L)).thenReturn(v);
        when(stepMapper.selectList(any())).thenReturn(List.of(step()));
        when(mediaMapper.selectList(any())).thenReturn(List.of());
        SopMaster master = new SopMaster();
        master.setId(50L);
        master.setCategoryId(7L);
        when(masterMapper.selectById(50L)).thenReturn(master);
        SopContentSnapshot snap = new SopContentSnapshot();
        snap.setId(900L);
        snap.setContentHash("ABCD");
        snap.setSnapshotSchemaVersion(SopConstants.SNAPSHOT_SCHEMA_VERSION);
        when(snapshotService.buildAndPersist(any(), any(), any(), any(), any(), any())).thenReturn(snap);
        com.bory.sop.domain.SopReviewPolicy policy = new com.bory.sop.domain.SopReviewPolicy();
        policy.setId(800L);
        when(policyService.resolveFor(master)).thenReturn(policy);
        when(policyService.listStages(800L)).thenReturn(List.of());
        when(policyService.buildSnapshotJson(any(), any())).thenReturn("{\"policyCode\":\"DEFAULT\"}");
        when(reviewMapper.selectList(any())).thenReturn(List.of());
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);

        service.submit(1L, 9L);

        verify(reviewService).recordSubmit(any(), any(), any(), any());
        ArgumentCaptor<SopVersion> patch = ArgumentCaptor.forClass(SopVersion.class);
        verify(versionMapper).updateById(patch.capture());
        SopVersion p = patch.getValue();
        assertEquals("REVIEWING", p.getVersionStatus());
        assertEquals(Long.valueOf(900L), p.getSnapshotId());
        assertEquals("ABCD", p.getContentHash());
        assertEquals("ABCD", p.getSnapshotHash());
        assertEquals(Long.valueOf(9L), p.getSubmittedBy());
    }

    @Test
    void stepEditRejectedOutsideDraft()
    {
        when(versionMapper.selectById(1L)).thenReturn(version(1L, "REVIEWING"));
        assertThrows(ServiceException.class, () -> service.saveSteps(1L, List.of(step()), 9L));
    }

    private static SopVersion version(Long id, String status)
    {
        SopVersion v = new SopVersion();
        v.setId(id);
        v.setSopId(50L);
        v.setVersionSeq(2);
        v.setVersionNo("V2.0");
        v.setVersionStatus(status);
        v.setVersion(0);
        return v;
    }

    private static SopStep step()
    {
        SopStep s = new SopStep();
        s.setStepNo(1);
        s.setStepTitle("开机检查");
        s.setStepType("ACTION");
        return s;
    }

    private static SopSuspendRequest suspend(String reason)
    {
        SopSuspendRequest r = new SopSuspendRequest();
        r.setReason(reason);
        return r;
    }

    private static SopRetireRequest retire(String reason)
    {
        SopRetireRequest r = new SopRetireRequest();
        r.setReason(reason);
        return r;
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
