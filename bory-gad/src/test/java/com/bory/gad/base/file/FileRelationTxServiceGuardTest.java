package com.bory.gad.base.file;

import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.BaseTestSupport;
import com.bory.gad.base.file.constants.FileConstants;
import com.bory.gad.base.file.domain.GadFileRelation;
import com.bory.gad.base.file.mapper.GadFileRelationMapper;
import com.bory.gad.base.file.service.impl.FileRelationTxService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 附件关系写事务：绑定逐行落库逐行审计并记录首个关联 ID；解绑 CAS 冲突抛错且不落审计/幂等，
 * CAS 成功后写 ACTIVE → INACTIVE 审计与幂等。
 */
class FileRelationTxServiceGuardTest extends BaseGuardTestBase {

    private GadFileRelationMapper relationMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private FileRelationTxService txService;

    @BeforeAll
    static void initTables() {
        BaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        relationMapper = mock(GadFileRelationMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new FileRelationTxService(relationMapper, auditTrail, idempotencyGuard);
    }

    private GadFileRelation relationRow(long fileId) {
        GadFileRelation row = new GadFileRelation();
        row.setFileId(fileId);
        row.setFileCategory("CONTRACT");
        row.setFileName("合同.pdf");
        row.setFileVersion(1);
        row.setIsCover(0);
        row.setRelationStatus(FileConstants.STATUS_ACTIVE);
        return row;
    }

    @Test
    void bind_insertsRowsAuditsEachAndRecordsFirstId() {
        AtomicLong sequence = new AtomicLong(100L);
        when(relationMapper.insert(any(GadFileRelation.class))).thenAnswer(invocation -> {
            GadFileRelation row = invocation.getArgument(0);
            row.setId(sequence.getAndIncrement());
            return 1;
        });
        GadFileRelation first = relationRow(9L);
        GadFileRelation second = relationRow(10L);

        Long result = txService.bind(1L, Arrays.asList(first, second), operator, "k", "fp");

        assertEquals(100L, result);
        assertEquals(100L, first.getId());
        assertEquals(101L, second.getId());
        assertEquals(1L, first.getCompanyId());
        assertEquals(2L, first.getCreatedBy());
        assertNotNull(first.getCreatedAt());
        verify(relationMapper, times(2)).insert(any(GadFileRelation.class));
        verify(auditTrail).logStatus(1L, FileConstants.BIZ_TYPE, 100L, StatusLog.DIM_BUSINESS, null,
                FileConstants.STATUS_ACTIVE, FileConstants.ACTION_BIND, operator, null);
        verify(auditTrail).logStatus(1L, FileConstants.BIZ_TYPE, 101L, StatusLog.DIM_BUSINESS, null,
                FileConstants.STATUS_ACTIVE, FileConstants.ACTION_BIND, operator, null);
        verify(idempotencyGuard).record(FileConstants.BIZ_TYPE, "k", "fp", 100L, 1L, 2L);
    }

    @Test
    void unbind_casFailureThrowsConflictThenSuccess() {
        GadFileRelation current = relationRow(9L);
        current.setId(82L);
        GadFileRelation patch = new GadFileRelation();
        patch.setRelationStatus(FileConstants.STATUS_INACTIVE);
        when(relationMapper.update(any(GadFileRelation.class), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.unbind(1L, current, patch, "文件替换", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("附件关联记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), anyString(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(relationMapper.update(any(GadFileRelation.class), any())).thenReturn(1);

        txService.unbind(1L, current, patch, "文件替换", operator, "k", "fp");

        verify(auditTrail).logStatus(1L, FileConstants.BIZ_TYPE, 82L, StatusLog.DIM_BUSINESS,
                FileConstants.STATUS_ACTIVE, FileConstants.STATUS_INACTIVE, FileConstants.ACTION_UNBIND,
                operator, "文件替换");
        verify(idempotencyGuard).record(FileConstants.BIZ_TYPE, "k", "fp", 82L, 1L, 2L);
    }
}
