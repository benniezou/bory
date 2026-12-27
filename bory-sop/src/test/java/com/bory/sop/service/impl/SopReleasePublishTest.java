package com.bory.sop.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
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
import com.bory.common.exception.ServiceException;
import com.bory.common.support.BusinessNumberGenerator;
import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopRelease;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopPublishRequest;
import com.bory.sop.domain.vo.SopPublishResultVO;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopMediaMapper;
import com.bory.sop.mapper.SopReleaseMapper;
import com.bory.sop.mapper.SopStepMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopContentSnapshotService;
import com.bory.sop.support.SopConstants;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * T1 发布事务测试（§6.1）：顶替旧版 + 指针切换 + 幂等重入 + I2 拒绝 + 哈希断言。
 */
class SopReleasePublishTest
{
    private SopVersionMapper versionMapper;

    private SopMasterMapper masterMapper;

    private SopStepMapper stepMapper;

    private SopMediaMapper mediaMapper;

    private SopReleaseMapper releaseMapper;

    private ISopContentSnapshotService snapshotService;

    private BoryDomainEventBus eventBus;

    private SopReleaseServiceImpl service;

    private SopMaster master;

    private SopVersion version;

    private List<SopStep> steps;

    private List<SopMedia> medias;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SopRelease.class);
        versionMapper = mock(SopVersionMapper.class);
        masterMapper = mock(SopMasterMapper.class);
        stepMapper = mock(SopStepMapper.class);
        mediaMapper = mock(SopMediaMapper.class);
        releaseMapper = mock(SopReleaseMapper.class);
        snapshotService = mock(ISopContentSnapshotService.class);
        eventBus = mock(BoryDomainEventBus.class);
        BusinessNumberGenerator numberGenerator = mock(BusinessNumberGenerator.class);
        when(numberGenerator.next(eq(SopConstants.NUMBER_SOP_RELEASE), any())).thenReturn("REL-20261227-000001");

        service = new SopReleaseServiceImpl();
        inject(service, "versionMapper", versionMapper);
        inject(service, "masterMapper", masterMapper);
        inject(service, "stepMapper", stepMapper);
        inject(service, "mediaMapper", mediaMapper);
        inject(service, "releaseMapper", releaseMapper);
        inject(service, "snapshotService", snapshotService);
        inject(service, "numberGenerator", numberGenerator);
        inject(service, "eventBus", eventBus);

        master = new SopMaster();
        master.setId(50L);
        master.setSopCode("SOP-A001");

        version = new SopVersion();
        version.setId(1L);
        version.setSopId(50L);
        version.setVersionSeq(2);
        version.setVersionNo("V2.0");
        version.setVersionStatus("REVIEWING");
        version.setApprovedTime(new Date(System.currentTimeMillis() - 60_000L));
        version.setEffectiveTime(new Date(System.currentTimeMillis() - 3_600_000L));
        version.setSnapshotId(900L);
        version.setVersion(0);

        SopStep step = new SopStep();
        step.setStepNo(1);
        step.setStepTitle("开机检查");
        step.setStepType("ACTION");
        steps = List.of(step);
        medias = List.of();

        // canonical 哈希断言用一致输入
        version.setContentHash(SopVersionServiceImpl.canonicalHash(master, version, steps, medias));

        when(versionMapper.selectById(1L)).thenReturn(version);
        when(versionMapper.selectForUpdate(1L)).thenReturn(version);
        when(masterMapper.selectForUpdate(50L)).thenReturn(master);
        when(stepMapper.selectList(any())).thenReturn(steps);
        when(mediaMapper.selectList(any())).thenReturn(medias);
        SopContentSnapshot snapshot = new SopContentSnapshot();
        snapshot.setId(900L);
        snapshot.setContentHash(version.getContentHash());
        when(snapshotService.getById(900L)).thenReturn(snapshot);
        when(versionMapper.updateById(any(SopVersion.class))).thenReturn(1);
        when(masterMapper.updateEffectivePointer(any(), any())).thenReturn(1);
    }

    @Test
    void publishSupersedesOldVersionAndMovesPointer()
    {
        SopVersion old = new SopVersion();
        old.setId(2L);
        old.setSopId(50L);
        old.setVersionSeq(1);
        old.setVersionStatus("EFFECTIVE");
        old.setEffectiveTime(new Date(System.currentTimeMillis() - 86_400_000L));
        when(versionMapper.selectOverlapping(eq(50L), any(), any(), eq(1L))).thenReturn(List.of(old));
        when(releaseMapper.selectOne(any(), anyBoolean())).thenReturn(null);
        when(versionMapper.supersedeOnPublish(50L, 1L, version.getEffectiveTime())).thenReturn(1);

        SopPublishResultVO vo = service.publish(1L, new SopPublishRequest(), 77L);

        assertFalse(vo.isAlreadyReleased());
        assertEquals("EFFECTIVE", vo.getVersionStatus());
        assertEquals("REL-20261227-000001", vo.getReleaseCode());
        // 步骤⑧：旧版 EFFECTIVE→SUPERSEDED；步骤⑨：主档指针切到新版本
        verify(versionMapper).supersedeOnPublish(50L, 1L, version.getEffectiveTime());
        verify(masterMapper).updateEffectivePointer(50L, 1L);
        verify(eventBus).publishEvent(any(com.bory.sop.domain.event.SopVersionLifecycleEvent.class));
    }

    @Test
    void repeatPublishIsIdempotent()
    {
        SopRelease existed = new SopRelease();
        existed.setId(600L);
        existed.setReleaseCode("REL-20261227-000001");
        existed.setReleaseStatus(SopConstants.RELEASE_PUBLISHED);
        when(releaseMapper.selectOne(any(), anyBoolean())).thenReturn(existed);

        SopPublishResultVO vo = service.publish(1L, new SopPublishRequest(), 77L);

        assertTrue(vo.isAlreadyReleased());
        assertEquals(Long.valueOf(600L), vo.getReleaseId());
        // 幂等路径绝不重复触发状态迁移/指针/顶替
        verify(versionMapper, never()).updateById(any(SopVersion.class));
        verify(masterMapper, never()).updateEffectivePointer(any(), any());
        verify(versionMapper, never()).supersedeOnPublish(any(), any(), any());
    }

    @Test
    void overlappingScheduledVersionRejected()
    {
        // I2：同 sop 存在区间相交的 SCHEDULED 版本 → 拒绝发布（不自动合并）
        SopVersion scheduled = new SopVersion();
        scheduled.setId(3L);
        scheduled.setVersionStatus("SCHEDULED");
        when(versionMapper.selectOverlapping(eq(50L), any(), any(), eq(1L))).thenReturn(List.of(scheduled));
        when(releaseMapper.selectOne(any(), anyBoolean())).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(1L, new SopPublishRequest(), 77L));
        assertTrue(ex.getMessage().contains("I2"));
    }

    @Test
    void contentDriftSinceSubmitRejected()
    {
        version.setContentHash("0".repeat(64));
        when(versionMapper.selectOverlapping(eq(50L), any(), any(), eq(1L))).thenReturn(List.of());
        when(releaseMapper.selectOne(any(), anyBoolean())).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.publish(1L, new SopPublishRequest(), 77L));
    }

    @Test
    void notApprovedVersionCannotPublish()
    {
        version.setApprovedTime(null);
        when(releaseMapper.selectOne(any(), anyBoolean())).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.publish(1L, new SopPublishRequest(), 77L));
    }

    @Test
    void futureEffectivePublishSchedulesWithoutPointerMove()
    {
        // 预定生效：G2-1——SCHEDULED 不进主档指针、不顶替旧版
        version.setEffectiveTime(new Date(System.currentTimeMillis() + 86_400_000L));
        version.setContentHash(SopVersionServiceImpl.canonicalHash(master, version, steps, medias));
        when(versionMapper.selectOverlapping(eq(50L), any(), any(), eq(1L))).thenReturn(List.of());
        when(releaseMapper.selectOne(any(), anyBoolean())).thenReturn(null);

        SopPublishResultVO vo = service.publish(1L, new SopPublishRequest(), 77L);

        assertEquals("SCHEDULED", vo.getVersionStatus());
        verify(masterMapper, never()).updateEffectivePointer(any(), any());
        verify(versionMapper, never()).supersedeOnPublish(any(), any(), any());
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
