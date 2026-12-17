package com.bory.gad.resource.usage;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceMaintenance;
import com.bory.gad.resource.usage.domain.ResourceMaintenanceLine;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceMapper;
import com.bory.gad.resource.usage.service.impl.ResourceMaintenanceTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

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
 * 办公资源维护写事务守卫：建单唯一键翻译/明细落库/审计与幂等键、草稿修改与明细整体替换、
 * 计划/开始（资源档案回写 MAINTENANCE）/完成（结果截断）/验收（资源回写容错）/取消（处理中释放资源）的
 * CAS 失败回滚与审计截断。
 */
class ResourceMaintenanceTxGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_MAINTENANCE;

    private ResourceMaintenanceMapper maintenanceMapper;

    private ResourceMaintenanceLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceMaintenanceTxService txService;

    @BeforeEach
    void setUp() {
        maintenanceMapper = mock(ResourceMaintenanceMapper.class);
        lineMapper = mock(ResourceMaintenanceLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceMaintenanceTxService(maintenanceMapper, lineMapper, archiveMapper,
                auditTrail, idempotencyGuard);
    }

    private ResourceMaintenance maintenance(long id, long companyId, String status) {
        ResourceMaintenance maintenance = new ResourceMaintenance();
        maintenance.setId(id);
        maintenance.setCompanyId(companyId);
        maintenance.setMaintenanceNo("GAD-RM-000001");
        maintenance.setResourceId(10L);
        maintenance.setMaintenanceType("REPAIR");
        maintenance.setSourceType("FAULT");
        maintenance.setMaintenanceContent("更换滤芯");
        maintenance.setStatus(status);
        maintenance.setCreatedBy(7L);
        return maintenance;
    }

    private ResourceArchive resource(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setStatus(UsageConstants.RESOURCE_STATUS_AVAILABLE);
        return resource;
    }

    private ResourceMaintenanceLine line(long id, String itemCode) {
        ResourceMaintenanceLine line = new ResourceMaintenanceLine();
        line.setId(id);
        line.setLineNo(1);
        line.setItemCode(itemCode);
        line.setItemName("滤芯");
        return line;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsMaintenanceLinesAuditAndIdempotency() {
        ResourceMaintenance maintenance = maintenance(0L, 1L, null);
        maintenance.setId(null);
        ResourceMaintenanceLine line = line(0L, "FILTER");
        doAnswer(invocation -> {
            invocation.<ResourceMaintenance>getArgument(0).setId(500L);
            return 1;
        }).when(maintenanceMapper).insert(any(ResourceMaintenance.class));

        Long result = txService.create(maintenance, List.of(line), operator, "k", "fp");

        assertEquals(500L, result);
        verify(maintenanceMapper).insert(maintenance);
        assertEquals(UsageConstants.MAINTENANCE_STATUS_DRAFT, maintenance.getStatus());
        assertEquals(2L, maintenance.getCreatedBy());
        assertNotNull(maintenance.getCreatedAt());
        assertNotNull(maintenance.getUpdatedAt());
        assertNull(line.getId());
        assertEquals(500L, line.getMaintenanceId());
        assertNotNull(line.getCreatedAt());
        verify(lineMapper).insert(line);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(UsageConstants.MAINTENANCE_STATUS_DRAFT), eq(UsageConstants.ACTION_CREATE),
                eq(operator), eq("更换滤芯"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(maintenanceMapper.insert(any(ResourceMaintenance.class)))
                .thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(maintenance(0L, 1L, null), List.of(), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("维护单号已存在"));
        verify(lineMapper, never()).insert(any(ResourceMaintenanceLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update / replaceLines

    @Test
    void update_rejectsStaleRow() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        ResourceMaintenance patch = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        when(maintenanceMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源维护任务已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_persistsPatchAndAudits() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        ResourceMaintenance patch = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        patch.setMaintenanceContent("新内容");
        when(maintenanceMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, operator, "k", "fp");

        verify(maintenanceMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_DRAFT), eq(UsageConstants.MAINTENANCE_STATUS_DRAFT),
                eq(UsageConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    @Test
    void replaceLines_deletesInsertsAndAudits() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        ResourceMaintenanceLine line = line(0L, "FILTER");

        txService.replaceLines(current, List.of(line), operator, "k", "fp");

        verify(lineMapper).delete(any());
        assertEquals(500L, line.getMaintenanceId());
        assertNotNull(line.getCreatedAt());
        verify(lineMapper).insert(line);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_PLANNED), eq(UsageConstants.MAINTENANCE_STATUS_PLANNED),
                eq(UsageConstants.ACTION_REPLACE_LINES), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ plan

    @Test
    void plan_rejectsStaleRow() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        when(maintenanceMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.plan(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源维护任务已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void plan_persistsAuditAndIdempotency() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);

        txService.plan(current, operator, "k", "fp");

        verify(maintenanceMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_DRAFT), eq(UsageConstants.MAINTENANCE_STATUS_PLANNED),
                eq(UsageConstants.ACTION_PLAN), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ start

    @Test
    void start_rejectsStaleMaintenance() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        when(maintenanceMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.start(current, resource(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源维护任务已被他人修改或删除"));
        verify(archiveMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void start_rejectsStaleArchive() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.start(current, resource(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void start_updatesMaintenanceAndArchive() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.start(current, resource(10L, 1L), operator, "k", "fp");

        verify(maintenanceMapper).update(isNull(), any());
        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_PLANNED), eq(UsageConstants.MAINTENANCE_STATUS_PROCESSING),
                eq(UsageConstants.ACTION_START), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ finish

    @Test
    void finish_rejectsStaleRow() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PROCESSING);
        when(maintenanceMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.finish(current, "已修复", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源维护任务已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void finish_persistsAuditAndTruncatesResultDescription() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PROCESSING);
        String longResult = "维护结果".repeat(200);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);

        txService.finish(current, longResult, operator, "k", "fp");

        ArgumentCaptor<String> resultCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_PROCESSING),
                eq(UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE),
                eq(UsageConstants.ACTION_FINISH), eq(operator), resultCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, resultCaptor.getValue().length());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ accept

    @Test
    void accept_rejectsStaleRow() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE);
        when(maintenanceMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.accept(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源维护任务已被他人修改或删除"));
        verify(archiveMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void accept_releasesResourceWhenInMaintenance() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.accept(current, operator, "k", "fp");

        verify(maintenanceMapper).update(isNull(), any());
        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE),
                eq(UsageConstants.MAINTENANCE_STATUS_COMPLETED),
                eq(UsageConstants.ACTION_ACCEPT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    @Test
    void accept_toleratesResourceNotInMaintenance() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        txService.accept(current, operator, "k", "fp");

        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE),
                eq(UsageConstants.MAINTENANCE_STATUS_COMPLETED),
                eq(UsageConstants.ACTION_ACCEPT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ cancel

    @Test
    void cancel_rejectsStaleRow() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        when(maintenanceMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "计划变更", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源维护任务已被他人修改或删除"));
        verify(archiveMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_processingReleasesResource() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PROCESSING);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, "计划变更", operator, "k", "fp");

        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_PROCESSING),
                eq(UsageConstants.MAINTENANCE_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), eq("计划变更"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    @Test
    void cancel_plannedDoesNotTouchArchive() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, "计划变更", operator, "k", "fp");

        verify(archiveMapper, never()).update(any(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_PLANNED),
                eq(UsageConstants.MAINTENANCE_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), eq("计划变更"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(500L), eq(1L), eq(2L));
    }

    @Test
    void cancel_truncatesOverlongReason() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        String longReason = "取消原因".repeat(200);
        when(maintenanceMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(500L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.MAINTENANCE_STATUS_DRAFT),
                eq(UsageConstants.MAINTENANCE_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), reasonCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
    }
}
