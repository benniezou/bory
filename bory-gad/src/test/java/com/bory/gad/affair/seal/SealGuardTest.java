package com.bory.gad.affair.seal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.dto.SealQuery;
import com.bory.gad.affair.seal.dto.SealUpsertRequest;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.service.impl.SealServiceImpl;
import com.bory.gad.affair.seal.service.impl.SealTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 印章档案：编码唯一、新建默认 DRAFT、仅可编辑状态允许修改、状态机流转与启停用日期回填、公司隔离。
 */
class SealGuardTest extends Affair2BGuardTestBase {

    private SealTxService txService;

    private SealMapper sealMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private SealServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(SealTxService.class);
        sealMapper = mock(SealMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new SealServiceImpl(txService, sealMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private SealUpsertRequest createRequest() {
        SealUpsertRequest request = new SealUpsertRequest();
        request.setCompanyId(1L);
        request.setSealCode("SEAL-001");
        request.setSealName("公司公章");
        request.setSealType("company");
        request.setCustodianEmployeeId(100L);
        request.setCustodianName("王五");
        return request;
    }

    private Seal seal(long id, String status) {
        Seal seal = new Seal();
        seal.setId(id);
        seal.setCompanyId(1L);
        seal.setSealCode("SEAL-001");
        seal.setSealName("公司公章");
        seal.setSealType("COMPANY");
        seal.setSealStatus(status);
        seal.setCustodianEmployeeId(100L);
        seal.setCustodianName("王五");
        return seal;
    }

    @Test
    void create_defaultsDraftAndCreatedBy() {
        when(sealMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(Seal.class), eq(operator), eq("k"), anyString())).thenReturn(10L);

        String result = service.create(createRequest(), "k");

        assertEquals("10", result);
        ArgumentCaptor<Seal> captor = ArgumentCaptor.forClass(Seal.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        Seal saved = captor.getValue();
        assertEquals(SealConstants.STATUS_DRAFT, saved.getSealStatus());
        assertEquals("COMPANY", saved.getSealType());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("SEAL-001", saved.getSealCode());
    }

    @Test
    void create_rejectsDuplicateSealCode() {
        when(sealMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("印章编码已存在"));
        verify(txService, never()).create(any(), any(), any(), any());
    }

    @Test
    void create_validatesRequiredFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        SealUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        SealUpsertRequest noCode = createRequest();
        noCode.setSealCode(" ");
        ServiceException exCode = assertThrows(ServiceException.class, () -> service.create(noCode, "k"));
        assertTrue(exCode.getMessage().contains("印章编码不能为空"));

        SealUpsertRequest noName = createRequest();
        noName.setSealName(" ");
        ServiceException exName = assertThrows(ServiceException.class, () -> service.create(noName, "k"));
        assertTrue(exName.getMessage().contains("印章名称不能为空"));

        SealUpsertRequest badType = createRequest();
        badType.setSealType("STAMP");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("印章类型不正确"));

        SealUpsertRequest noCustodianId = createRequest();
        noCustodianId.setCustodianEmployeeId(null);
        ServiceException exCustodianId = assertThrows(ServiceException.class,
                () -> service.create(noCustodianId, "k"));
        assertTrue(exCustodianId.getMessage().contains("保管人员工ID不能为空"));

        SealUpsertRequest noCustodianName = createRequest();
        noCustodianName.setCustodianName(" ");
        ServiceException exCustodianName = assertThrows(ServiceException.class,
                () -> service.create(noCustodianName, "k"));
        assertTrue(exCustodianName.getMessage().contains("保管人姓名不能为空"));
    }

    @Test
    void update_requiresIdAndEditableStatus() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.update(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        SealUpsertRequest noId = createRequest();
        ServiceException exId = assertThrows(ServiceException.class, () -> service.update(noId, "k"));
        assertTrue(exId.getMessage().contains("缺少印章档案ID"));

        SealUpsertRequest request = createRequest();
        request.setId(10L);
        when(txService.selectInCompany(1L, 10L)).thenReturn(seal(10L, SealConstants.STATUS_LOST));
        ServiceException exStatus = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(exStatus.getMessage().contains("当前状态不可修改印章档案，当前状态：LOST"));
        verify(txService, never()).update(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_succeedsAndChecksCodeUniqueness() {
        SealUpsertRequest request = createRequest();
        request.setId(10L);
        request.setSealCode("SEAL-002");
        Seal current = seal(10L, SealConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        when(sealMapper.selectCount(any())).thenReturn(0L);

        service.update(request, "k");

        ArgumentCaptor<Seal> captor = ArgumentCaptor.forClass(Seal.class);
        verify(txService).update(eq(1L), eq(current), captor.capture(), eq(operator), eq("k"), anyString());
        Seal patch = captor.getValue();
        assertEquals(10L, patch.getId());
        assertEquals("SEAL-002", patch.getSealCode());
        assertNotNull(patch.getUpdatedAt());

        when(sealMapper.selectCount(any())).thenReturn(2L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(ex.getMessage().contains("印章编码已存在"));
    }

    @Test
    void changeStatus_allowsDraftToActiveAndSetsEnabledDate() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(seal(10L, SealConstants.STATUS_DRAFT));

        service.changeStatus(1L, 10L, "active", "k");

        ArgumentCaptor<Seal> captor = ArgumentCaptor.forClass(Seal.class);
        verify(txService).transition(eq(1L), eq(10L), eq(SealConstants.STATUS_DRAFT), captor.capture(),
                eq(SealConstants.ACTION_STATUS), isNull(), eq(operator), eq("k"), anyString());
        Seal patch = captor.getValue();
        assertEquals(SealConstants.STATUS_ACTIVE, patch.getSealStatus());
        assertEquals(LocalDate.now(), patch.getEnabledDate());
        assertNull(patch.getDisabledDate());
    }

    @Test
    void changeStatus_rejectsIllegalTransitions() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(seal(10L, SealConstants.STATUS_DRAFT));
        when(txService.selectInCompany(1L, 11L)).thenReturn(seal(11L, SealConstants.STATUS_ACTIVE));
        when(txService.selectInCompany(1L, 12L)).thenReturn(seal(12L, SealConstants.STATUS_LOST));
        when(txService.selectInCompany(1L, 13L)).thenReturn(seal(13L, SealConstants.STATUS_CLOSED));

        ServiceException exDraft = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, "CLOSED", "k"));
        assertTrue(exDraft.getMessage().contains("印章状态不能从 DRAFT 变更为 CLOSED"));

        ServiceException exActive = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 11L, "DRAFT", "k"));
        assertTrue(exActive.getMessage().contains("印章状态不能从 ACTIVE 变更为 DRAFT"));

        ServiceException exLost = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 12L, "ACTIVE", "k"));
        assertTrue(exLost.getMessage().contains("印章状态不能从 LOST 变更为 ACTIVE"));

        ServiceException exClosed = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 13L, "ACTIVE", "k"));
        assertTrue(exClosed.getMessage().contains("印章状态不能从 CLOSED 变更为 ACTIVE"));

        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void changeStatus_blankOrUnknownTargetRejected() {
        ServiceException exBlank = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, " ", "k"));
        assertTrue(exBlank.getMessage().contains("目标状态不能为空"));

        ServiceException exUnknown = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, "BROKEN", "k"));
        assertTrue(exUnknown.getMessage().contains("目标印章状态不正确，仅支持 DRAFT/ACTIVE/SUSPENDED/LOST/DESTROYED/CLOSED"));
    }

    @Test
    void changeStatus_closedSetsDisabledDateWithoutOverridingExisting() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(seal(10L, SealConstants.STATUS_ACTIVE));

        service.changeStatus(1L, 10L, "CLOSED", "k");

        ArgumentCaptor<Seal> captor = ArgumentCaptor.forClass(Seal.class);
        verify(txService).transition(eq(1L), eq(10L), eq(SealConstants.STATUS_ACTIVE), captor.capture(),
                eq(SealConstants.ACTION_STATUS), isNull(), eq(operator), eq("k"), anyString());
        Seal patch = captor.getValue();
        assertEquals(SealConstants.STATUS_CLOSED, patch.getSealStatus());
        assertEquals(LocalDate.now(), patch.getDisabledDate());
        assertNull(patch.getEnabledDate());

        Seal alreadyClosed = seal(11L, SealConstants.STATUS_ACTIVE);
        alreadyClosed.setDisabledDate(LocalDate.of(2025, 1, 1));
        when(txService.selectInCompany(1L, 11L)).thenReturn(alreadyClosed);
        service.changeStatus(1L, 11L, "DESTROYED", "k");
        ArgumentCaptor<Seal> second = ArgumentCaptor.forClass(Seal.class);
        verify(txService).transition(eq(1L), eq(11L), eq(SealConstants.STATUS_ACTIVE), second.capture(),
                eq(SealConstants.ACTION_STATUS), isNull(), eq(operator), eq("k"), anyString());
        assertNull(second.getValue().getDisabledDate());
    }

    @Test
    void changeStatus_suspendedReactivatesAndKeepsExistingEnabledDate() {
        Seal suspended = seal(10L, SealConstants.STATUS_SUSPENDED);
        suspended.setEnabledDate(LocalDate.of(2025, 6, 1));
        when(txService.selectInCompany(1L, 10L)).thenReturn(suspended);

        service.changeStatus(1L, 10L, "ACTIVE", "k");

        ArgumentCaptor<Seal> captor = ArgumentCaptor.forClass(Seal.class);
        verify(txService).transition(eq(1L), eq(10L), eq(SealConstants.STATUS_SUSPENDED), captor.capture(),
                eq(SealConstants.ACTION_STATUS), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(SealConstants.STATUS_ACTIVE, captor.getValue().getSealStatus());
        assertNull(captor.getValue().getEnabledDate());
    }

    @Test
    void companyIsolation_missingSealRejected() {
        when(txService.selectInCompany(1L, 99L)).thenReturn(null);

        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.detail(1L, 99L));
        assertTrue(exMissing.getMessage().contains("印章档案不存在或无权访问"));

        ServiceException exNoCompany = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 10L, "ACTIVE", "k"));
        assertTrue(exNoCompany.getMessage().contains("缺少公司ID"));
    }

    @Test
    void idempotentReplaySkipsCreateAndUpdate() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(5L);

        assertEquals("5", service.create(createRequest(), "k"));
        verify(sealMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), any(), any());

        SealUpsertRequest request = createRequest();
        request.setId(10L);
        service.update(request, "k");
        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any());
    }

    @Test
    void page_requiresQueryAndCompany() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        ServiceException exCompany = assertThrows(ServiceException.class, () -> service.page(new SealQuery()));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));
    }
}
