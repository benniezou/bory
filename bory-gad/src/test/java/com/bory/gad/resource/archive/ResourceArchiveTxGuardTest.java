package com.bory.gad.resource.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceAttributeValue;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.domain.ResourceSource;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceAttributeValueMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceLocationHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import com.bory.gad.resource.archive.mapper.ResourceSourceMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import com.bory.gad.resource.archive.service.impl.ResourceArchiveTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 档案写事务守卫：主档/属性/来源/批次/版本/历史/审计/幂等键同事务落库，
 * 唯一键冲突翻译、CAS 失败回滚拦截与审计原因截断。
 */
class ResourceArchiveTxGuardTest extends ResourceArchiveGuardTestBase {

    private static final String BIZ = ResourceArchiveConstants.BIZ_ARCHIVE;

    private ResourceArchiveMapper archiveMapper;

    private ResourceBatchMapper batchMapper;

    private ResourceAttributeValueMapper attributeValueMapper;

    private ResourceVersionMapper versionMapper;

    private ResourceStatusHistoryMapper statusHistoryMapper;

    private ResourceSourceMapper sourceMapper;

    private ResourceLocationHistoryMapper locationHistoryMapper;

    private ResourceOwnershipMapper ownershipMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceArchiveTxService txService;

    @BeforeEach
    void setUp() {
        archiveMapper = mock(ResourceArchiveMapper.class);
        batchMapper = mock(ResourceBatchMapper.class);
        attributeValueMapper = mock(ResourceAttributeValueMapper.class);
        versionMapper = mock(ResourceVersionMapper.class);
        statusHistoryMapper = mock(ResourceStatusHistoryMapper.class);
        sourceMapper = mock(ResourceSourceMapper.class);
        locationHistoryMapper = mock(ResourceLocationHistoryMapper.class);
        ownershipMapper = mock(ResourceOwnershipMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceArchiveTxService(archiveMapper, batchMapper, attributeValueMapper,
                versionMapper, statusHistoryMapper, sourceMapper, locationHistoryMapper, ownershipMapper,
                auditTrail, idempotencyGuard);
    }

    private ResourceArchive archive(long id, long companyId, String status, int versionNo) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setCategoryId(5L);
        resource.setResourceCode("GAD-RS-000001");
        resource.setResourceName("投影仪");
        resource.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        resource.setQuantity(BigDecimal.ONE);
        resource.setStatus(status);
        resource.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
        resource.setVersionNo(versionNo);
        return resource;
    }

    private ResourceVersion version(int versionNo, String reason) {
        ResourceVersion version = new ResourceVersion();
        version.setVersionNo(versionNo);
        version.setChangeReason(reason);
        version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_UPDATE);
        version.setAfterSnapshot("{}");
        return version;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsDraftAttributesSourcesAuditAndIdempotency() {
        ResourceArchive resource = archive(0L, 1L, null, 0);
        resource.setId(null);
        resource.setResourceCode("SHOULD-BE-CLEARED");
        doAnswer(invocation -> {
            invocation.<ResourceArchive>getArgument(0).setId(100L);
            return 1;
        }).when(archiveMapper).insert(any(ResourceArchive.class));
        ResourceAttributeValue attribute = new ResourceAttributeValue();
        attribute.setId(9L);
        attribute.setFieldCode("color");
        attribute.setFieldType("TEXT");
        ResourceSource source = new ResourceSource();
        source.setId(9L);
        source.setSourceType(ResourceArchiveConstants.SOURCE_PURCHASE);

        Long result = txService.create(resource, List.of(attribute), List.of(source), operator, "k", "fp");

        assertEquals(100L, result);
        verify(archiveMapper).insert(resource);
        assertNull(resource.getResourceCode());
        assertEquals(ResourceArchiveConstants.STATUS_DRAFT, resource.getStatus());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED, resource.getOwnershipStatus());
        assertEquals(1, resource.getVersionNo());
        assertEquals(2L, resource.getCreatedBy());
        assertEquals(2L, resource.getUpdatedBy());
        assertNotNull(resource.getCreatedAt());
        assertNotNull(resource.getUpdatedAt());
        verify(attributeValueMapper).insert(attribute);
        assertNull(attribute.getId());
        assertEquals(100L, attribute.getResourceId());
        assertNotNull(attribute.getUpdatedAt());
        verify(sourceMapper).insert(source);
        assertNull(source.getId());
        assertEquals(100L, source.getResourceId());
        assertEquals(1L, source.getCompanyId());
        assertNotNull(source.getCreatedAt());
        verify(batchMapper, never()).insert(any(ResourceBatch.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(ResourceArchiveConstants.STATUS_DRAFT), eq(ResourceArchiveConstants.ACTION_CREATE),
                eq(operator), eq(ResourceArchiveConstants.DEFAULT_CREATE_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(100L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        ResourceArchive resource = archive(0L, 1L, null, 0);
        when(archiveMapper.insert(any(ResourceArchive.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(resource, List.of(), List.of(), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("资源编码已存在"));
        verify(attributeValueMapper, never()).insert(any(ResourceAttributeValue.class));
        verify(sourceMapper, never()).insert(any(ResourceSource.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ updateDraft

    @Test
    void updateDraft_rejectsStaleRow() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.updateDraft(current, patch, List.of(), true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(attributeValueMapper, never()).delete(any());
        verify(attributeValueMapper, never()).insert(any(ResourceAttributeValue.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void updateDraft_replacesAttributesAndAudits() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        patch.setResourceName("新投影仪");
        ResourceAttributeValue attribute = new ResourceAttributeValue();
        attribute.setId(7L);
        attribute.setFieldCode("color");
        attribute.setFieldType("TEXT");
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.updateDraft(current, patch, List.of(attribute), true, operator, "k", "fp");

        verify(archiveMapper).update(isNull(), any());
        verify(attributeValueMapper).delete(any());
        verify(attributeValueMapper).insert(attribute);
        assertNull(attribute.getId());
        assertEquals(10L, attribute.getResourceId());
        assertNotNull(attribute.getUpdatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.STATUS_DRAFT), eq(ResourceArchiveConstants.STATUS_DRAFT),
                eq(ResourceArchiveConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(1L), eq(2L));
    }

    @Test
    void updateDraft_skipsAttributeReplacementWhenNotReplacing() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.updateDraft(current, patch, null, false, operator, "k", "fp");

        verify(attributeValueMapper, never()).delete(any());
        verify(attributeValueMapper, never()).insert(any(ResourceAttributeValue.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.STATUS_DRAFT), eq(ResourceArchiveConstants.STATUS_DRAFT),
                eq(ResourceArchiveConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ confirm

    @Test
    void confirm_rejectsStaleRow() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        ResourceBatch batch = new ResourceBatch();
        batch.setBatchNo("GAD-RS-000001-B001");
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, "GAD-RS-000001", batch, version(1, "建档确认"),
                        new ResourceStatusHistory(), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(versionMapper, never()).insert(any(ResourceVersion.class));
        verify(statusHistoryMapper, never()).insert(any(ResourceStatusHistory.class));
        verify(batchMapper, never()).insert(any(ResourceBatch.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_persistsVersionHistoryBatchAuditAndIdempotency() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        ResourceBatch batch = new ResourceBatch();
        batch.setId(8L);
        batch.setBatchNo("GAD-RS-000001-B001");
        batch.setTotalQty(new BigDecimal("10"));
        batch.setAvailableQty(new BigDecimal("10"));
        ResourceVersion version = version(0, ResourceArchiveConstants.DEFAULT_CONFIRM_REASON);
        version.setVersionNo(null);
        version.setBeforeSnapshot("before-should-be-cleared?");
        ResourceStatusHistory history = new ResourceStatusHistory();
        history.setBeforeStatus("WRONG");
        history.setAfterStatus("WRONG");
        history.setSourceType("WRONG");
        history.setChangeReason(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, "GAD-RS-000001", batch, version, history, operator, "k", "fp");

        verify(archiveMapper).update(isNull(), any());
        verify(versionMapper).insert(version);
        assertNull(version.getId());
        assertEquals(1L, version.getCompanyId());
        assertEquals(10L, version.getResourceId());
        assertEquals(1, version.getVersionNo());
        assertEquals(2L, version.getSubmitterId());
        assertNotNull(version.getSubmittedAt());
        assertNotNull(version.getEffectiveAt());
        assertNotNull(version.getCreatedAt());
        verify(statusHistoryMapper).insert(history);
        assertNull(history.getId());
        assertEquals(1L, history.getCompanyId());
        assertEquals(10L, history.getResourceId());
        assertEquals(ResourceArchiveConstants.STATUS_DRAFT, history.getBeforeStatus());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, history.getAfterStatus());
        assertEquals(ResourceArchiveConstants.SOURCE_TYPE_CONFIRM, history.getSourceType());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        verify(batchMapper).insert(batch);
        assertNull(batch.getId());
        assertEquals(10L, batch.getResourceId());
        assertEquals(0L, batch.getVersionNo());
        assertNotNull(batch.getCreatedAt());
        assertNotNull(batch.getUpdatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.STATUS_DRAFT), eq(ResourceArchiveConstants.STATUS_AVAILABLE),
                eq(ResourceArchiveConstants.ACTION_CONFIRM), eq(operator),
                eq(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(1L), eq(2L));
    }

    @Test
    void confirm_withoutInitialBatchSkipsBatchInsert() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT, 1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, "GAD-RS-000001", null, version(1, "建档确认"),
                new ResourceStatusHistory(), operator, "k", "fp");

        verify(versionMapper).insert(any(ResourceVersion.class));
        verify(statusHistoryMapper).insert(any(ResourceStatusHistory.class));
        verify(batchMapper, never()).insert(any(ResourceBatch.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.STATUS_DRAFT), eq(ResourceArchiveConstants.STATUS_AVAILABLE),
                eq(ResourceArchiveConstants.ACTION_CONFIRM), eq(operator),
                eq(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ transition

    @Test
    void transition_rejectsStaleRow() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_MAINTENANCE, 2);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.transition(current, patch, version(2, "设备保养"),
                        new ResourceStatusHistory(), ResourceArchiveConstants.ACTION_STATUS,
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(versionMapper, never()).insert(any(ResourceVersion.class));
        verify(statusHistoryMapper, never()).insert(any(ResourceStatusHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void transition_persistsVersionHistoryAndTruncatesAuditReason() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_MAINTENANCE, 2);
        String longReason = "R".repeat(600);
        ResourceStatusHistory history = new ResourceStatusHistory();
        history.setBeforeStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        history.setAfterStatus(ResourceArchiveConstants.STATUS_MAINTENANCE);
        history.setChangeReason(longReason);
        history.setSourceType(ResourceArchiveConstants.SOURCE_TYPE_STATUS);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.transition(current, patch, version(2, longReason), history,
                ResourceArchiveConstants.ACTION_STATUS, operator, "k", "fp");

        verify(versionMapper).insert(any(ResourceVersion.class));
        verify(statusHistoryMapper).insert(history);
        assertEquals(1L, history.getCompanyId());
        assertEquals(10L, history.getResourceId());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.STATUS_AVAILABLE), eq(ResourceArchiveConstants.STATUS_MAINTENANCE),
                eq(ResourceArchiveConstants.ACTION_STATUS), eq(operator), eq(longReason.substring(0, 500)));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ changeLocation

    @Test
    void changeLocation_rejectsStaleRow() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 2);
        patch.setCurrentLocationId(40L);
        ResourceLocationHistory history = new ResourceLocationHistory();
        history.setChangeReason("搬库");
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.changeLocation(current, patch, history, version(2, "搬库"),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(locationHistoryMapper, never()).insert(any(ResourceLocationHistory.class));
        verify(versionMapper, never()).insert(any(ResourceVersion.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void changeLocation_persistsHistoryVersionAuditAndIdempotency() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 2);
        patch.setCurrentLocationId(40L);
        ResourceLocationHistory history = new ResourceLocationHistory();
        history.setLocationRole(ResourceArchiveConstants.LOCATION_ROLE_STORAGE);
        history.setBeforeLocationId(30L);
        history.setAfterLocationId(40L);
        history.setChangeReason("搬库");
        history.setConfirmerId(9L);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.changeLocation(current, patch, history, version(2, "搬库"), operator, "k", "fp");

        verify(archiveMapper).update(isNull(), any());
        verify(locationHistoryMapper).insert(history);
        assertNull(history.getId());
        assertEquals(1L, history.getCompanyId());
        assertEquals(10L, history.getResourceId());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getEffectiveAt());
        assertNotNull(history.getConfirmedAt());
        assertNotNull(history.getCreatedAt());
        verify(versionMapper).insert(any(ResourceVersion.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.STATUS_AVAILABLE), eq(ResourceArchiveConstants.STATUS_AVAILABLE),
                eq(ResourceArchiveConstants.ACTION_LOCATION), eq(operator), eq("搬库"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ changeOwnership

    @Test
    void changeOwnership_rejectsStaleRow() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 2);
        patch.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_DEPARTMENT);
        ResourceOwnership ownership = new ResourceOwnership();
        ownership.setRelationType(ResourceArchiveConstants.RELATION_MANAGEMENT);
        ownership.setOwnerType(ResourceArchiveConstants.OWNER_DEPARTMENT);
        ownership.setDeptId(3L);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.changeOwnership(current, patch, ownership, version(2, "调整归属"),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(ownershipMapper, never()).update(any(), any());
        verify(ownershipMapper, never()).insert(any(ResourceOwnership.class));
        verify(versionMapper, never()).insert(any(ResourceVersion.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void changeOwnership_deactivatesPreviousAndInsertsNewOwnership() {
        ResourceArchive current = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 1);
        ResourceArchive patch = archive(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE, 2);
        patch.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_DEPARTMENT);
        ResourceOwnership ownership = new ResourceOwnership();
        ownership.setId(55L);
        ownership.setRelationType(ResourceArchiveConstants.RELATION_MANAGEMENT);
        ownership.setOwnerType(ResourceArchiveConstants.OWNER_DEPARTMENT);
        ownership.setDeptId(3L);
        ownership.setIsCurrent(1);
        ownership.setChangeReason("调整归属");
        ownership.setValidTo(java.time.LocalDateTime.now());
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.changeOwnership(current, patch, ownership, version(2, "调整归属"), operator, "k", "fp");

        verify(archiveMapper).update(isNull(), any());
        verify(ownershipMapper).update(isNull(), any());
        verify(ownershipMapper).insert(ownership);
        assertNull(ownership.getId());
        assertEquals(1L, ownership.getCompanyId());
        assertEquals(10L, ownership.getResourceId());
        assertNotNull(ownership.getValidFrom());
        assertNull(ownership.getValidTo());
        assertEquals(1, ownership.getIsCurrent());
        assertEquals(2L, ownership.getConfirmedBy());
        assertNotNull(ownership.getConfirmedAt());
        assertNotNull(ownership.getCreatedAt());
        verify(versionMapper).insert(any(ResourceVersion.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.STATUS_AVAILABLE), eq(ResourceArchiveConstants.STATUS_AVAILABLE),
                eq(ResourceArchiveConstants.ACTION_OWNERSHIP), eq(operator), eq("调整归属"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(1L), eq(2L));
    }
}
