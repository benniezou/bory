package com.bory.gad.base.contract;

import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.BaseTestSupport;
import com.bory.gad.base.contract.constants.ContractConstants;
import com.bory.gad.base.contract.domain.Contract;
import com.bory.gad.base.contract.domain.ContractVersion;
import com.bory.gad.base.contract.dto.ContractUpsertRequest;
import com.bory.gad.base.contract.mapper.ContractMapper;
import com.bory.gad.base.contract.mapper.ContractVersionMapper;
import com.bory.gad.base.contract.service.impl.GadContractServiceImpl;
import com.bory.gad.base.contract.service.impl.ContractTxService;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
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
 * 行政合同：编码与版本 v1 生成、期间重叠拦截、仅草稿可改、金额/期间校验、
 * 自审隔离（审核/驳回/终止）、驳回/终止原因必填、关闭状态守卫。
 */
class ContractServiceImplGuardTest extends BaseGuardTestBase {

    private ContractTxService txService;

    private ContractMapper contractMapper;

    private ContractVersionMapper versionMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private ObjectMapper objectMapper;

    private GadContractServiceImpl service;

    @BeforeAll
    static void initTables() {
        BaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(ContractTxService.class);
        contractMapper = mock(ContractMapper.class);
        versionMapper = mock(ContractVersionMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        objectMapper = mock(ObjectMapper.class);
        service = new GadContractServiceImpl(txService, contractMapper, versionMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator, objectMapper);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"snapshot\":true}");
    }

    private ContractUpsertRequest request() {
        ContractUpsertRequest request = new ContractUpsertRequest();
        request.setCompanyId(1L);
        request.setContractName("保洁服务合同");
        request.setContractType("CLEANING");
        request.setProviderId(5L);
        request.setStartDate(LocalDate.of(2026, 1, 1));
        request.setEndDate(LocalDate.of(2026, 12, 31));
        request.setContractAmount(new BigDecimal("120000.00"));
        return request;
    }

    private Contract contract(long id, String status) {
        Contract contract = new Contract();
        contract.setId(id);
        contract.setCompanyId(1L);
        contract.setContractCode("GAD-CTR-000001");
        contract.setContractName("保洁服务合同");
        contract.setContractType("CLEANING");
        contract.setProviderId(5L);
        contract.setStartDate(LocalDate.of(2026, 1, 1));
        contract.setEndDate(LocalDate.of(2026, 12, 31));
        contract.setContractAmount(new BigDecimal("120000.00"));
        contract.setStatus(status);
        contract.setCreatedBy(3L);
        return contract;
    }

    private ContractVersion version(int versionNo, long submitterId) {
        ContractVersion version = new ContractVersion();
        version.setId(77L);
        version.setCompanyId(1L);
        version.setContractId(10L);
        version.setVersionNo(versionNo);
        version.setChangeType(ContractConstants.CHANGE_CREATE);
        version.setSubmitterId(submitterId);
        return version;
    }

    @Test
    void create_generatesCodeAndVersionV1() {
        when(contractMapper.selectCount(any())).thenReturn(0L);
        when(numberGenerator.next("GAD_CONTRACT", 1L)).thenReturn("GAD-CTR-000001");
        when(txService.create(any(Contract.class), any(ContractVersion.class), eq(operator), eq("k"),
                anyString())).thenReturn(42L);

        String result = service.create(request(), "k");

        assertEquals("42", result);
        ArgumentCaptor<Contract> contractCaptor = ArgumentCaptor.forClass(Contract.class);
        ArgumentCaptor<ContractVersion> versionCaptor = ArgumentCaptor.forClass(ContractVersion.class);
        verify(txService).create(contractCaptor.capture(), versionCaptor.capture(), eq(operator), eq("k"),
                anyString());
        Contract saved = contractCaptor.getValue();
        assertEquals(ContractConstants.STATUS_DRAFT, saved.getStatus());
        assertEquals("GAD-CTR-000001", saved.getContractCode());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(0, saved.getRenewalFlag());
        ContractVersion savedVersion = versionCaptor.getValue();
        assertEquals(1, savedVersion.getVersionNo());
        assertEquals(ContractConstants.CHANGE_CREATE, savedVersion.getChangeType());
        assertNull(savedVersion.getBeforeSnapshot());
        assertNotNull(savedVersion.getAfterSnapshot());
        assertEquals("新建合同", savedVersion.getChangeReason());
        assertEquals(2L, savedVersion.getSubmitterId());
        assertNotNull(savedVersion.getSubmittedAt());
        verify(contractMapper).selectCount(any());
    }

    @Test
    void create_rejectsOverlappingContract() {
        when(contractMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request(), "k"));

        assertTrue(ex.getMessage().contains("同一服务商同一合同类型在所选期间内已存在有效合同"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void update_rejectsNonDraft() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_ACTIVE));
        ContractUpsertRequest request = request();
        request.setId(10L);
        request.setChangeReason("调整范围");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("仅草稿合同可修改"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_requiresChangeReason() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_DRAFT));
        ContractUpsertRequest request = request();
        request.setId(10L);
        request.setChangeReason("   ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("变更原因不能为空"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_amendsVersion() {
        Contract current = contract(10L, ContractConstants.STATUS_DRAFT);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        when(versionMapper.selectOne(any())).thenReturn(version(1, 3L));
        ContractUpsertRequest request = request();
        request.setId(10L);
        request.setContractName("保洁服务合同V2");
        request.setChangeReason("调整服务范围");

        service.update(request, "k");

        ArgumentCaptor<Contract> patchCaptor = ArgumentCaptor.forClass(Contract.class);
        ArgumentCaptor<ContractVersion> versionCaptor = ArgumentCaptor.forClass(ContractVersion.class);
        verify(txService).update(eq(1L), patchCaptor.capture(), versionCaptor.capture(),
                eq(operator), eq("k"), anyString());
        Contract patch = patchCaptor.getValue();
        assertEquals("保洁服务合同V2", patch.getContractName());
        assertNull(patch.getStatus());
        assertEquals(2L, patch.getUpdatedBy());
        ContractVersion savedVersion = versionCaptor.getValue();
        assertEquals(2, savedVersion.getVersionNo());
        assertEquals(ContractConstants.CHANGE_AMEND, savedVersion.getChangeType());
        assertNotNull(savedVersion.getBeforeSnapshot());
        assertNotNull(savedVersion.getAfterSnapshot());
        assertEquals("调整服务范围", savedVersion.getChangeReason());
        assertEquals(2L, savedVersion.getSubmitterId());
    }

    @Test
    void submit_rejectsZeroAndNullAmount() {
        Contract nullAmount = contract(10L, ContractConstants.STATUS_DRAFT);
        nullAmount.setContractAmount(null);
        when(txService.selectInCompany(1L, 10L)).thenReturn(nullAmount);

        ServiceException ex1 = assertThrows(ServiceException.class, () -> service.submit(1L, 10L, "k"));
        assertTrue(ex1.getMessage().contains("合同金额必须大于 0"));

        Contract zeroAmount = contract(10L, ContractConstants.STATUS_DRAFT);
        zeroAmount.setContractAmount(BigDecimal.ZERO);
        when(txService.selectInCompany(1L, 10L)).thenReturn(zeroAmount);

        ServiceException ex2 = assertThrows(ServiceException.class, () -> service.submit(1L, 10L, "k"));
        assertTrue(ex2.getMessage().contains("合同金额必须大于 0"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(), any(),
                any(), any(), anyString(), anyString());
    }

    @Test
    void submit_rejectsOverlappingContract() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_DRAFT));
        when(contractMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("同一服务商同一合同类型在所选期间内已存在有效合同"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(), any(),
                any(), any(), anyString(), anyString());
    }

    @Test
    void submit_draftTransitionsToPending() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_DRAFT));
        when(contractMapper.selectCount(any())).thenReturn(0L);

        service.submit(1L, 10L, "k");

        ArgumentCaptor<Contract> patchCaptor = ArgumentCaptor.forClass(Contract.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ContractConstants.STATUS_DRAFT),
                patchCaptor.capture(), eq(ContractConstants.ACTION_SUBMIT), isNull(), isNull(), isNull(),
                isNull(), eq(operator), eq("k"), anyString());
        assertEquals(ContractConstants.STATUS_PENDING, patchCaptor.getValue().getStatus());
        assertEquals("GAD-CTR-000001", patchCaptor.getValue().getContractCode());
    }

    @Test
    void approve_rejectsCreatorAndSubmitterThenApproves() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_PENDING));
        when(versionMapper.selectOne(any())).thenReturn(version(1, 8L));

        setOperator(3L);
        ServiceException exCreator = assertThrows(ServiceException.class,
                () -> service.approve(1L, 10L, "同意", "k"));
        assertTrue(exCreator.getMessage().contains("不能由合同制单人/提交人本人审核"));

        setOperator(8L);
        ServiceException exSubmitter = assertThrows(ServiceException.class,
                () -> service.approve(1L, 10L, "同意", "k"));
        assertTrue(exSubmitter.getMessage().contains("不能由合同制单人/提交人本人审核"));

        setOperator(2L);
        service.approve(1L, 10L, "同意", "k");

        ArgumentCaptor<Contract> patchCaptor = ArgumentCaptor.forClass(Contract.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ContractConstants.STATUS_PENDING),
                patchCaptor.capture(), eq(ContractConstants.ACTION_APPROVE), isNull(),
                eq(ContractConstants.REVIEW_APPROVED), eq("同意"), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(ContractConstants.STATUS_ACTIVE, patchCaptor.getValue().getStatus());
    }

    @Test
    void reject_requiresReasonThenTransitions() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_PENDING));
        when(versionMapper.selectOne(any())).thenReturn(version(1, 8L));
        setOperator(2L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.reject(1L, 10L, "   ", "k"));
        assertTrue(ex.getMessage().contains("驳回原因不能为空"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(), any(),
                any(), any(), anyString(), anyString());

        service.reject(1L, 10L, "金额与预算不符", "k");

        ArgumentCaptor<Contract> patchCaptor = ArgumentCaptor.forClass(Contract.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ContractConstants.STATUS_PENDING),
                patchCaptor.capture(), eq(ContractConstants.ACTION_REJECT), isNull(),
                eq(ContractConstants.REVIEW_REJECTED), eq("金额与预算不符"), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(ContractConstants.STATUS_REJECTED, patchCaptor.getValue().getStatus());
    }

    @Test
    void terminate_requiresReasonAndRejectsCreator() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_ACTIVE));

        setOperator(3L);
        ServiceException exCreator = assertThrows(ServiceException.class,
                () -> service.terminate(1L, 10L, "服务商无法履约", "k"));
        assertTrue(exCreator.getMessage().contains("终止操作人不能是合同制单人本人，请交由他人处理"));

        setOperator(2L);
        ServiceException exReason = assertThrows(ServiceException.class,
                () -> service.terminate(1L, 10L, "   ", "k"));
        assertTrue(exReason.getMessage().contains("终止原因不能为空"));

        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(), any(),
                any(), any(), anyString(), anyString());
    }

    @Test
    void terminate_activeWritesTerminateVersion() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_ACTIVE));
        when(versionMapper.selectOne(any())).thenReturn(version(1, 3L));
        setOperator(2L);

        service.terminate(1L, 10L, "服务商无法履约", "k");

        ArgumentCaptor<Contract> patchCaptor = ArgumentCaptor.forClass(Contract.class);
        ArgumentCaptor<ContractVersion> versionCaptor = ArgumentCaptor.forClass(ContractVersion.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ContractConstants.STATUS_ACTIVE),
                patchCaptor.capture(), eq(ContractConstants.ACTION_TERMINATE), isNull(), isNull(),
                eq("服务商无法履约"), versionCaptor.capture(), eq(operator), eq("k"), anyString());
        Contract patch = patchCaptor.getValue();
        assertEquals(ContractConstants.STATUS_TERMINATED, patch.getStatus());
        assertEquals("服务商无法履约", patch.getTerminationReason());
        assertNotNull(patch.getTerminatedAt());
        ContractVersion savedVersion = versionCaptor.getValue();
        assertEquals(2, savedVersion.getVersionNo());
        assertEquals(ContractConstants.CHANGE_TERMINATE, savedVersion.getChangeType());
        assertNotNull(savedVersion.getBeforeSnapshot());
        assertNotNull(savedVersion.getAfterSnapshot());
        assertEquals("服务商无法履约", savedVersion.getChangeReason());
        assertEquals(2L, savedVersion.getSubmitterId());
    }

    @Test
    void close_rejectsDraftThenClosesActive() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.close(1L, 10L, null, "k"));
        assertTrue(ex.getMessage().contains("仅生效、已到期或已终止的合同可关闭"));
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), any(), any(), any(),
                any(), any(), anyString(), anyString());

        when(txService.selectInCompany(1L, 10L)).thenReturn(contract(10L, ContractConstants.STATUS_ACTIVE));
        service.close(1L, 10L, "合同履约完毕", "k");

        ArgumentCaptor<Contract> patchCaptor = ArgumentCaptor.forClass(Contract.class);
        verify(txService).transition(eq(1L), eq(10L), eq(ContractConstants.STATUS_ACTIVE),
                patchCaptor.capture(), eq(ContractConstants.ACTION_CLOSE), isNull(), isNull(),
                eq("合同履约完毕"), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(ContractConstants.STATUS_CLOSED, patchCaptor.getValue().getStatus());
    }
}
