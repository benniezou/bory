package com.bory.pm.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.DeliverableVersion;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.dto.DeliverableHandoverDTO;
import com.bory.pm.domain.dto.DeliverableVersionReviewDTO;
import com.bory.pm.domain.dto.DeliverableVersionSaveDTO;
import com.bory.pm.domain.dto.DeliverableWaiveDTO;
import com.bory.pm.mapper.DeliverableVersionMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.SopReferenceReader;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 交付物版本六态状态机 + NATIVE/REFERENCE 二分校验守卫（pm-spec §1.3/§2.2，AUDIT-002 §十）。
 * <p>
 * 转换表冻结口径：DRAFT→SUBMITTED→UNDER_REVIEW→ACCEPTED/REJECTED；
 * SUBMITTED/UNDER_REVIEW/REJECTED→WITHDRAWN；ACCEPTED/WITHDRAWN 终态（SUPERSEDED 派生不落库）。
 * 校验①同成果同版本号唯一；校验②NATIVE 必 file_id+content_hash 且禁 authority 字段；
 * 校验③REFERENCE 权威三项齐且禁文件三件套；校验④ACCEPTED 后不可再变更（含 content_hash）；
 * 不变量二：HANDOVER/WAIVED 封版禁再提交新版本。
 *
 * @author bory
 */
class DeliverableVersionLifecycleTest
{
    private static final Long DELIVERABLE_ID = 11L;
    private static final Long PROJECT_ID = 7L;
    private static final Long VERSION_ID = 50L;

    private DeliverableVersionMapper versionMapper;
    private ProjectDeliverableMapper deliverableMapper;
    private IProjectService projectService;
    private SopReferenceReader sopReferenceReader;
    private DeliverableVersionServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, DeliverableVersion.class);
        TableInfoHelper.initTableInfo(assistant, ProjectDeliverable.class);

        versionMapper = mock(DeliverableVersionMapper.class);
        deliverableMapper = mock(ProjectDeliverableMapper.class);
        projectService = mock(IProjectService.class);
        sopReferenceReader = mock(SopReferenceReader.class);
        service = new DeliverableVersionServiceImpl(versionMapper, deliverableMapper,
                projectService, sopReferenceReader);

        when(versionMapper.updateById(any(DeliverableVersion.class))).thenReturn(1);
        when(deliverableMapper.updateById(any(ProjectDeliverable.class))).thenReturn(1);
        when(sopReferenceReader.inspect(any(), any())).thenReturn(SopReferenceReader.Result.UNKNOWN);
    }

    /* ================= 桩装配 ================= */

    private ProjectDeliverable deliverable(String sourceType, String deliveryStatus)
    {
        ProjectDeliverable deliverable = new ProjectDeliverable();
        deliverable.setId(DELIVERABLE_ID);
        deliverable.setProjectId(PROJECT_ID);
        deliverable.setSourceType(sourceType);
        deliverable.setDeliveryStatus(deliveryStatus);
        deliverable.setAuthorityModule("REFERENCE".equals(sourceType) ? "SOP" : null);
        when(deliverableMapper.selectById(DELIVERABLE_ID)).thenReturn(deliverable);
        return deliverable;
    }

    private DeliverableVersion version(Long id, String submitStatus)
    {
        DeliverableVersion version = new DeliverableVersion();
        version.setId(id);
        version.setDeliverableId(DELIVERABLE_ID);
        version.setVersionNo("V1.0");
        version.setSubmitStatus(submitStatus);
        version.setFrozenFlag(0);
        version.setVersion(0);
        when(versionMapper.selectById(id)).thenReturn(version);
        return version;
    }

    private DeliverableVersionSaveDTO nativeDto()
    {
        DeliverableVersionSaveDTO dto = new DeliverableVersionSaveDTO();
        dto.setVersionNo("V1.0");
        dto.setFileId(900L);
        dto.setContentHash("sha256:abc");
        return dto;
    }

    /* ================= 状态机全转换 ================= */

    @Test
    void draftToSubmittedRecordsSubmitter()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        DeliverableVersion draft = version(VERSION_ID, ProjectConstants.VERSION_DRAFT);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("zhangsan");
            assertTrue(service.submit(VERSION_ID));
        }
        ArgumentCaptor<DeliverableVersion> captor = ArgumentCaptor.forClass(DeliverableVersion.class);
        verify(versionMapper).updateById(captor.capture());
        assertEquals(ProjectConstants.VERSION_SUBMITTED, captor.getValue().getSubmitStatus());
        assertEquals("zhangsan", captor.getValue().getSubmittedBy());
        assertEquals(draft.getId(), captor.getValue().getId());
    }

    @Test
    void submittedToUnderReviewThenAcceptedWritesReviewFourElements()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_IN_REVIEW);
        version(VERSION_ID, ProjectConstants.VERSION_SUBMITTED);
        assertTrue(service.startReview(VERSION_ID));

        DeliverableVersionReviewDTO dto = new DeliverableVersionReviewDTO();
        dto.setResult("ACCEPT");
        dto.setOpinion("按图纸复核合格");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            assertTrue(service.review(VERSION_ID, dto));
        }
        ArgumentCaptor<DeliverableVersion> captor = ArgumentCaptor.forClass(DeliverableVersion.class);
        verify(versionMapper, org.mockito.Mockito.times(2)).updateById(captor.capture());
        DeliverableVersion accepted = captor.getAllValues().get(1);
        assertEquals(ProjectConstants.VERSION_ACCEPTED, accepted.getSubmitStatus());
        assertEquals("ACCEPT", accepted.getReviewResult());
        assertEquals(9L, accepted.getReviewerUserId());
        assertEquals("按图纸复核合格", accepted.getReviewOpinion());
        assertTrue(accepted.getReviewedAt() != null);
    }

    @Test
    void submittedCanRejectAndRejectedCanWithdraw()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_REJECTED);
        DeliverableVersion draft = version(VERSION_ID, ProjectConstants.VERSION_SUBMITTED);
        DeliverableVersionReviewDTO dto = new DeliverableVersionReviewDTO();
        dto.setResult("REJECT");
        dto.setOpinion("尺寸超差");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            assertTrue(service.review(VERSION_ID, dto));
            // 纯 mock 下 selectById 返回同一实例，直接断言状态机推进结果
            assertEquals(ProjectConstants.VERSION_REJECTED, draft.getSubmitStatus());
            assertEquals("REJECT", draft.getReviewResult());
            assertTrue(service.withdraw(VERSION_ID));
            assertEquals(ProjectConstants.VERSION_WITHDRAWN, draft.getSubmitStatus());
        }
        verify(versionMapper, org.mockito.Mockito.times(2)).updateById(any(DeliverableVersion.class));
    }

    @Test
    void acceptedIsTerminalSuperseededNotPersisted()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_ACCEPTED);
        version(VERSION_ID, ProjectConstants.VERSION_ACCEPTED);
        DeliverableVersionReviewDTO review = new DeliverableVersionReviewDTO();
        review.setResult("REJECT");
        review.setOpinion("试图改判");
        // ACCEPTED 终态：任何再变更（含撤回/改判）一律拒绝 → content_hash 随状态封死（校验④）
        ServiceException e = assertThrows(ServiceException.class, () -> service.review(VERSION_ID, review));
        assertTrue(e.getMessage().contains("ACCEPTED"));
        assertThrows(ServiceException.class, () -> service.withdraw(VERSION_ID));
    }

    @Test
    void draftCannotSkipToAccepted()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_IN_REVIEW);
        version(VERSION_ID, ProjectConstants.VERSION_DRAFT);
        DeliverableVersionReviewDTO dto = new DeliverableVersionReviewDTO();
        dto.setResult("ACCEPT");
        dto.setOpinion("越级验收");
        ServiceException e = assertThrows(ServiceException.class, () -> service.review(VERSION_ID, dto));
        assertTrue(e.getMessage().contains("DRAFT"));
    }

    @Test
    void withdrawnIsTerminal()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        version(VERSION_ID, ProjectConstants.VERSION_WITHDRAWN);
        assertThrows(ServiceException.class, () -> service.submit(VERSION_ID));
    }

    @Test
    void frozenVersionRowBlocksActions()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_HANDOVER);
        DeliverableVersion frozen = version(VERSION_ID, ProjectConstants.VERSION_SUBMITTED);
        frozen.setFrozenFlag(1);
        ServiceException e = assertThrows(ServiceException.class, () -> service.withdraw(VERSION_ID));
        assertTrue(e.getMessage().contains("冻结"));
    }

    @Test
    void reviewRejectsBlankOpinion()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_IN_REVIEW);
        version(VERSION_ID, ProjectConstants.VERSION_SUBMITTED);
        DeliverableVersionReviewDTO dto = new DeliverableVersionReviewDTO();
        dto.setResult("ACCEPT");
        assertThrows(ServiceException.class, () -> service.review(VERSION_ID, dto));
    }

    /* ================= NATIVE/REFERENCE 二分（校验①②③） ================= */

    @Test
    void nativeVersionRequiresFileIdAndContentHash()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        DeliverableVersionSaveDTO noFile = nativeDto();
        noFile.setFileId(null);
        assertThrows(ServiceException.class, () -> service.createVersion(DELIVERABLE_ID, noFile));

        DeliverableVersionSaveDTO noHash = nativeDto();
        noHash.setContentHash(null);
        assertThrows(ServiceException.class, () -> service.createVersion(DELIVERABLE_ID, noHash));

        DeliverableVersionSaveDTO withAuthority = nativeDto();
        withAuthority.setAuthorityObjectId("123");
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createVersion(DELIVERABLE_ID, withAuthority));
        assertTrue(e.getMessage().contains("authority"));
    }

    @Test
    void nativeHappyPathInsertsDraft()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        Long id = service.createVersion(DELIVERABLE_ID, nativeDto());
        ArgumentCaptor<DeliverableVersion> captor = ArgumentCaptor.forClass(DeliverableVersion.class);
        verify(versionMapper).insert(captor.capture());
        DeliverableVersion row = captor.getValue();
        assertEquals(ProjectConstants.SOURCE_NATIVE, row.getSourceType());
        assertEquals(ProjectConstants.VERSION_DRAFT, row.getSubmitStatus());
        assertEquals(900L, row.getFileId());
        assertEquals("sha256:abc", row.getContentHash());
        assertEquals(null, id); // id 由 Mapper 回填，纯 mock 下为空不影响流程
    }

    @Test
    void referenceVersionRequiresAuthorityAndRejectsFileCopies()
    {
        deliverable(ProjectConstants.SOURCE_REFERENCE, ProjectConstants.DELIVERY_PLANNED);
        DeliverableVersionSaveDTO missingPair = new DeliverableVersionSaveDTO();
        missingPair.setVersionNo("V1.0");
        missingPair.setAuthorityObjectId("123");
        assertThrows(ServiceException.class, () -> service.createVersion(DELIVERABLE_ID, missingPair));

        DeliverableVersionSaveDTO withFile = new DeliverableVersionSaveDTO();
        withFile.setVersionNo("V1.0");
        withFile.setAuthorityObjectId("123");
        withFile.setAuthorityVersion("V2");
        withFile.setFileId(900L);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createVersion(DELIVERABLE_ID, withFile));
        assertTrue(e.getMessage().contains("file_id"));

        DeliverableVersionSaveDTO withHash = new DeliverableVersionSaveDTO();
        withHash.setVersionNo("V1.0");
        withHash.setAuthorityObjectId("123");
        withHash.setAuthorityVersion("V2");
        withHash.setContentHash("sha256:x");
        assertThrows(ServiceException.class, () -> service.createVersion(DELIVERABLE_ID, withHash));

        // 合法 REFERENCE：三项齐（module 自主档）且无文件三件套；SOP 悬空仅登记不阻断（§2.1）
        DeliverableVersionSaveDTO ok = new DeliverableVersionSaveDTO();
        ok.setVersionNo("V1.0");
        ok.setAuthorityObjectId("123");
        ok.setAuthorityVersion("V2");
        service.createVersion(DELIVERABLE_ID, ok);
        ArgumentCaptor<DeliverableVersion> captor = ArgumentCaptor.forClass(DeliverableVersion.class);
        verify(versionMapper).insert(captor.capture());
        assertEquals(ProjectConstants.SOURCE_REFERENCE, captor.getValue().getSourceType());
        assertEquals("123", captor.getValue().getAuthorityObjectId());
    }

    @Test
    void versionSourceTypeMustMatchMaster()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        DeliverableVersionSaveDTO dto = nativeDto();
        dto.setSourceType(ProjectConstants.SOURCE_REFERENCE);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createVersion(DELIVERABLE_ID, dto));
        assertTrue(e.getMessage().contains("不一致"));
    }

    @Test
    void duplicateVersionNoRejected()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        when(versionMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createVersion(DELIVERABLE_ID, nativeDto()));
        assertTrue(e.getMessage().contains("版本号"));
    }

    @Test
    void handoverAndWaivedFreezeNewVersions()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_HANDOVER);
        assertThrows(ServiceException.class, () -> service.createVersion(DELIVERABLE_ID, nativeDto()));
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_WAIVED);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createVersion(DELIVERABLE_ID, nativeDto()));
        assertTrue(e.getMessage().contains("封版"));
    }

    /* ================= 豁免 / 移交 ================= */

    @Test
    void waiveRequiresReasonAndMarksWaivedWithTrail()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        DeliverableWaiveDTO empty = new DeliverableWaiveDTO();
        empty.setVersion(3);
        assertThrows(ServiceException.class, () -> service.waive(DELIVERABLE_ID, empty));

        DeliverableWaiveDTO dto = new DeliverableWaiveDTO();
        dto.setReason("客户确认无需该文档");
        dto.setVersion(3);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("boss");
            assertTrue(service.waive(DELIVERABLE_ID, dto));
        }
        ArgumentCaptor<ProjectDeliverable> captor = ArgumentCaptor.forClass(ProjectDeliverable.class);
        verify(deliverableMapper).updateById(captor.capture());
        assertEquals(ProjectConstants.DELIVERY_WAIVED, captor.getValue().getDeliveryStatus());
        assertTrue(captor.getValue().getRemark().contains("客户确认无需该文档"));
        assertTrue(captor.getValue().getRemark().contains("boss"));
    }

    @Test
    void handoverRequiresAcceptedAndFreezesRows()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_IN_REVIEW);
        DeliverableVersion accepted = new DeliverableVersion();
        accepted.setId(VERSION_ID);
        accepted.setDeliverableId(DELIVERABLE_ID);
        accepted.setSubmitStatus(ProjectConstants.VERSION_ACCEPTED);
        when(versionMapper.selectList(any(Wrapper.class))).thenReturn(List.of(accepted));

        service.handover(DELIVERABLE_ID, new DeliverableHandoverDTO());
        verify(versionMapper).update(any(), any());
        ArgumentCaptor<ProjectDeliverable> captor = ArgumentCaptor.forClass(ProjectDeliverable.class);
        verify(deliverableMapper).updateById(captor.capture());
        assertEquals(ProjectConstants.DELIVERY_HANDOVER, captor.getValue().getDeliveryStatus());
    }

    @Test
    void handoverWithoutAcceptedVersionRejected()
    {
        deliverable(ProjectConstants.SOURCE_NATIVE, ProjectConstants.DELIVERY_PLANNED);
        when(versionMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.handover(DELIVERABLE_ID, null));
        assertTrue(e.getMessage().contains("ACCEPTED"));
    }

    /* ================= EXIT 判据（§6） ================= */

    @Test
    void exitMissingOnlyCountsRequiredAcceptableWithoutAcceptedOrValidStatus()
    {
        ProjectDeliverable missing = new ProjectDeliverable();
        missing.setId(101L);
        missing.setProjectId(PROJECT_ID);
        missing.setRequiredFlag(1);
        missing.setAcceptRequired(1);
        missing.setDeliveryStatus(ProjectConstants.DELIVERY_PLANNED);

        ProjectDeliverable waived = new ProjectDeliverable();
        waived.setId(102L);
        waived.setProjectId(PROJECT_ID);
        waived.setRequiredFlag(1);
        waived.setAcceptRequired(1);
        waived.setDeliveryStatus(ProjectConstants.DELIVERY_WAIVED); // 存量兼容：WAIVED 视为满足

        ProjectDeliverable optional = new ProjectDeliverable();
        optional.setId(103L);
        optional.setProjectId(PROJECT_ID);
        optional.setRequiredFlag(0);
        optional.setAcceptRequired(1);
        optional.setDeliveryStatus(ProjectConstants.DELIVERY_PLANNED); // 非必需不参与判据

        ProjectDeliverable acceptedByRow = new ProjectDeliverable();
        acceptedByRow.setId(104L);
        acceptedByRow.setProjectId(PROJECT_ID);
        acceptedByRow.setRequiredFlag(1);
        acceptedByRow.setAcceptRequired(1);
        acceptedByRow.setDeliveryStatus(ProjectConstants.DELIVERY_IN_REVIEW);
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(missing, waived, optional, acceptedByRow));

        DeliverableVersion acceptedVersion = new DeliverableVersion();
        acceptedVersion.setDeliverableId(104L);
        acceptedVersion.setSubmitStatus(ProjectConstants.VERSION_ACCEPTED);
        when(versionMapper.selectList(any(Wrapper.class))).thenReturn(List.of(acceptedVersion));

        List<Long> missingIds = service.listExitMissingDeliverableIds(PROJECT_ID, null);
        assertEquals(List.of(101L), missingIds);
    }
}
