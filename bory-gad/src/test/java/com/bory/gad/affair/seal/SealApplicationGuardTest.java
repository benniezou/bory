package com.bory.gad.affair.seal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationDetailInput;
import com.bory.gad.affair.seal.dto.SealApplicationFileRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.mapper.SealApplicationDetailMapper;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealHistoryQueryMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealReferenceQueryMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.service.impl.SealApplicationServiceImpl;
import com.bory.gad.affair.seal.service.impl.SealApplicationTxService;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * ADM-09 V2.1 用印申请守卫：仅 ACTIVE 印章可建申请、部门由申请人派生、一申请多明细独立币种、
 * 期限单位 YEAR/MONTH/DAY 与到期日自动计算、手工改期必须留原因、状态动作前置守卫、无审批动作。
 */
class SealApplicationGuardTest extends Affair2BGuardTestBase {

    private SealApplicationTxService txService;

    private SealApplicationMapper applicationMapper;

    private SealApplicationDetailMapper detailMapper;

    private SealMapper sealMapper;

    private SealUsageRecordMapper usageMapper;

    private SealReferenceQueryMapper referenceMapper;

    private SealHistoryQueryMapper historyQueryMapper;

    private SealFileSupport fileSupport;

    private IdempotencyGuard idempotencyGuard;

    private IAffairHistoryService historyService;

    private ObjectMapper objectMapper;

    private SealApplicationServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(SealApplicationTxService.class);
        applicationMapper = mock(SealApplicationMapper.class);
        detailMapper = mock(SealApplicationDetailMapper.class);
        sealMapper = mock(SealMapper.class);
        usageMapper = mock(SealUsageRecordMapper.class);
        referenceMapper = mock(SealReferenceQueryMapper.class);
        historyQueryMapper = mock(SealHistoryQueryMapper.class);
        fileSupport = mock(SealFileSupport.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        historyService = mock(IAffairHistoryService.class);
        objectMapper = new ObjectMapper();
        service = new SealApplicationServiceImpl(txService, applicationMapper, detailMapper, sealMapper,
                usageMapper, referenceMapper, historyQueryMapper, fileSupport, idempotencyGuard,
                historyService, objectMapper);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(referenceMapper.countEmployee(anyLong())).thenReturn(1);
        when(referenceMapper.selectEmployeeOrgId(100L)).thenReturn(30L);
        when(referenceMapper.countEnabledCurrency(anyString())).thenReturn(1);
    }

    private Seal seal(long id, String status) {
        Seal seal = new Seal();
        seal.setId(id);
        seal.setSealCode("ADM-SEAL-000001");
        seal.setSealName("公司公章");
        seal.setSealType("COMPANY");
        seal.setSealStatus(status);
        seal.setCustodianEmployeeId(100L);
        return seal;
    }

    private SealApplication application(long id, String status) {
        SealApplication app = new SealApplication();
        app.setId(id);
        app.setApplicationNo("ADM-SA-000001");
        app.setSealId(50L);
        app.setApplicantEmployeeId(100L);
        app.setDepartmentId(30L);
        app.setUseTime(LocalDateTime.of(2026, 12, 20, 10, 0));
        app.setReason("合同用印");
        app.setApplicationStatus(status);
        return app;
    }

    private SealApplicationDetailInput detailInput(String currency, LocalDate start, int term, String unit) {
        SealApplicationDetailInput input = new SealApplicationDetailInput();
        input.setCounterpartyName("甲方公司");
        input.setDocumentType("采购合同");
        input.setDocumentAmount(new BigDecimal("100.00"));
        input.setCurrencyCode(currency);
        input.setStartDate(start);
        input.setContractTerm(term);
        input.setContractTermUnit(unit);
        return input;
    }

    private SealApplicationUpsertRequest requestWith(SealApplicationDetailInput... details) {
        SealApplicationUpsertRequest request = new SealApplicationUpsertRequest();
        request.setSealId(50L);
        request.setApplicantEmployeeId(100L);
        request.setUseTime(LocalDateTime.of(2026, 12, 20, 10, 0));
        request.setReason("合同用印");
        request.setDetails(Arrays.asList(details));
        return request;
    }

    private SealApplicationDetail existingDetail(long id) {
        SealApplicationDetail d = new SealApplicationDetail();
        d.setId(id);
        d.setApplicationId(20L);
        d.setCounterpartyName("甲方公司");
        d.setDocumentType("采购合同");
        d.setDocumentAmount(new BigDecimal("100.00"));
        d.setCurrencyCode("USD");
        d.setStartDate(LocalDate.of(2026, 1, 1));
        d.setContractTerm(1);
        d.setContractTermUnit("YEAR");
        d.setExpiryDate(LocalDate.of(2027, 1, 1));
        d.setExpiryManualFlag(0);
        d.setDocumentFileRelationId(900L);
        return d;
    }

    @Test
    @SuppressWarnings("unchecked")
    void create_derivesDepartmentAndComputesExpiryForYearMonthDay() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(txService.create(any(SealApplication.class), any(List.class), eq(operator), eq("k"), anyString()))
                .thenReturn(88L);
        LocalDate start = LocalDate.of(2026, 1, 1);
        SealApplicationUpsertRequest request = requestWith(
                detailInput("USD", start, 1, "YEAR"),
                detailInput("CNY", start, 6, "MONTH"),
                detailInput("USD", start, 90, "DAY"));
        request.getDetails().get(1).setCounterpartyName("乙方公司");
        request.getDetails().get(1).setDocumentAmount(new BigDecimal("5000.00"));

        assertEquals("88", service.create(request, "k"));
        ArgumentCaptor<SealApplication> appCaptor = ArgumentCaptor.forClass(SealApplication.class);
        ArgumentCaptor<List<SealApplicationDetail>> detailCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(appCaptor.capture(), detailCaptor.capture(), eq(operator), eq("k"), anyString());

        SealApplication savedApp = appCaptor.getValue();
        assertEquals(50L, savedApp.getSealId());
        assertEquals(100L, savedApp.getApplicantEmployeeId());
        assertEquals(30L, savedApp.getDepartmentId());
        assertEquals("合同用印", savedApp.getReason());

        List<SealApplicationDetail> savedDetails = detailCaptor.getValue();
        assertEquals(3, savedDetails.size());
        assertEquals(LocalDate.of(2027, 1, 1), savedDetails.get(0).getExpiryDate());
        assertEquals(0, savedDetails.get(0).getExpiryManualFlag());
        assertEquals("USD", savedDetails.get(0).getCurrencyCode());
        assertEquals(LocalDate.of(2026, 7, 1), savedDetails.get(1).getExpiryDate());
        assertEquals("CNY", savedDetails.get(1).getCurrencyCode());
        assertEquals(LocalDate.of(2026, 4, 1), savedDetails.get(2).getExpiryDate());
        assertEquals("DAY", savedDetails.get(2).getContractTermUnit());
        assertNull(savedDetails.get(0).getExpiryOverrideReason());
    }

    @Test
    void create_rejectsMissingOrNonActiveSeal() {
        when(sealMapper.selectById(50L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.create(requestWith(detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR")), "k"));
        assertTrue(exMissing.getMessage().contains("印章档案不存在"));

        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_DISABLED));
        ServiceException exDisabled = assertThrows(ServiceException.class,
                () -> service.create(requestWith(detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR")), "k"));
        assertTrue(exDisabled.getMessage().contains("仅 ACTIVE 状态印章可用于用印申请"));

        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_LOST));
        ServiceException exLost = assertThrows(ServiceException.class,
                () -> service.create(requestWith(detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR")), "k"));
        assertTrue(exLost.getMessage().contains("仅 ACTIVE 状态印章可用于用印申请"));
        verify(txService, never()).create(any(), any(), any(), any(), any());
    }

    @Test
    void create_requiresAtLeastOneDetail() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        SealApplicationUpsertRequest request = requestWith();
        request.setDetails(Collections.emptyList());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("请至少填写一条文件明细"));
    }

    @Test
    void create_validatesDetailCurrencyUnitAmountAndManualExpiryReason() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));

        SealApplicationDetailInput badCurrency = detailInput("XXX", LocalDate.of(2026, 1, 1), 1, "YEAR");
        when(referenceMapper.countEnabledCurrency("XXX")).thenReturn(0);
        ServiceException exCurrency = assertThrows(ServiceException.class,
                () -> service.create(requestWith(badCurrency), "k"));
        assertTrue(exCurrency.getMessage().contains("币种不存在或未启用"));

        SealApplicationDetailInput badUnit = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "WEEK");
        ServiceException exUnit = assertThrows(ServiceException.class,
                () -> service.create(requestWith(badUnit), "k"));
        assertTrue(exUnit.getMessage().contains("期限单位仅支持 YEAR/MONTH/DAY"));

        SealApplicationDetailInput negative = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        negative.setDocumentAmount(new BigDecimal("-1"));
        ServiceException exNegative = assertThrows(ServiceException.class,
                () -> service.create(requestWith(negative), "k"));
        assertTrue(exNegative.getMessage().contains("文件金额不能为负数"));

        SealApplicationDetailInput precision = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        precision.setDocumentAmount(new BigDecimal("1.234"));
        ServiceException exPrecision = assertThrows(ServiceException.class,
                () -> service.create(requestWith(precision), "k"));
        assertTrue(exPrecision.getMessage().contains("最多保留 2 位小数"));

        SealApplicationDetailInput manualNoReason = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        manualNoReason.setExpiryDate(LocalDate.of(2026, 6, 1));
        ServiceException exManual = assertThrows(ServiceException.class,
                () -> service.create(requestWith(manualNoReason), "k"));
        assertTrue(exManual.getMessage().contains("手工调整到期日必须填写调整原因"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void create_recordsManualExpiryOverrideReasonAndFlag() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(txService.create(any(SealApplication.class), any(List.class), eq(operator), eq("k"), anyString()))
                .thenReturn(89L);
        SealApplicationDetailInput manual = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        manual.setExpiryDate(LocalDate.of(2026, 6, 1));
        manual.setExpiryOverrideReason("按补充协议约定");
        service.create(requestWith(manual), "k");

        ArgumentCaptor<List<SealApplicationDetail>> captor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(any(SealApplication.class), captor.capture(), eq(operator), eq("k"), anyString());
        SealApplicationDetail saved = captor.getValue().get(0);
        assertEquals(LocalDate.of(2026, 6, 1), saved.getExpiryDate());
        assertEquals(1, saved.getExpiryManualFlag());
        assertTrue(saved.getExpiryOverrideReason().startsWith("明细["));
        assertTrue(saved.getExpiryOverrideReason().contains("手工调整到期日：按补充协议约定"));
        assertEquals("2027-01-01", saved.getExpiryChangeFrom());
    }

    @Test
    void update_onlyDraftEditableAndKeepsManualExpiryTrail() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_COMPLETED));
        SealApplicationUpsertRequest request = requestWith(detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR"));
        request.setId(20L);
        ServiceException exCompleted = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(exCompleted.getMessage().contains("仅草稿状态的用印申请可修改"));

        SealApplication draft = application(20L, SealApplicationConstants.APP_DRAFT);
        when(applicationMapper.selectOne(any())).thenReturn(draft);
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        SealApplicationDetail existing = existingDetail(7L);
        when(detailMapper.selectList(any())).thenReturn(Collections.singletonList(existing));

        SealApplicationDetailInput staleFile = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        staleFile.setId(7L);
        staleFile.setDocumentFileRelationId(901L);
        SealApplicationUpsertRequest staleRequest = requestWith(staleFile);
        staleRequest.setId(20L);
        ServiceException exStale = assertThrows(ServiceException.class, () -> service.update(staleRequest, "k"));
        assertTrue(exStale.getMessage().contains("附件关系已变化"));

        SealApplicationDetailInput kept = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        kept.setId(7L);
        kept.setDocumentFileRelationId(900L);
        kept.setExpiryDate(LocalDate.of(2026, 6, 1));
        kept.setExpiryOverrideReason("协商改期");
        SealApplicationUpsertRequest updateRequest = requestWith(kept);
        updateRequest.setId(20L);
        service.update(updateRequest, "k");

        ArgumentCaptor<List<SealApplicationDetail>> detailCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(draft), any(SealApplication.class), detailCaptor.capture(),
                eq(Collections.singleton(7L)), eq(Collections.emptyList()), eq(operator), eq("k"), anyString());
        SealApplicationDetail updated = detailCaptor.getValue().get(0);
        assertEquals(7L, updated.getId());
        assertEquals(LocalDate.of(2026, 6, 1), updated.getExpiryDate());
        assertEquals(1, updated.getExpiryManualFlag());
        assertEquals("2027-01-01", updated.getExpiryChangeFrom());
        assertTrue(updated.getExpiryOverrideReason().contains("手工调整到期日：协商改期"));
        assertEquals(900L, updated.getDocumentFileRelationId());
        assertNull(updated.getDocumentFileId());
    }

    @Test
    void register_requiresDraftActiveSealAndDetails() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(detailMapper.selectCount(any())).thenReturn(2L);
        SealApplicationActionRequest action = new SealApplicationActionRequest();
        action.setReason("登记说明");
        action.setOperatorEmployeeId(100L);
        action.setActualDocumentCount(2);
        action.setUsageResult("success");
        service.register(20L, action, "k");

        ArgumentCaptor<SealUsageRecord> usageCaptor = ArgumentCaptor.forClass(SealUsageRecord.class);
        verify(txService).register(any(SealApplication.class), usageCaptor.capture(), eq("登记说明"),
                eq(operator), eq("k"), anyString());
        assertEquals("SUCCESS", usageCaptor.getValue().getUsageResult());
        assertEquals(2, usageCaptor.getValue().getActualDocumentCount());
        assertEquals(100L, usageCaptor.getValue().getOperatorEmployeeId());

        when(detailMapper.selectCount(any())).thenReturn(0L);
        ServiceException exNoDetail = assertThrows(ServiceException.class,
                () -> service.register(20L, new SealApplicationActionRequest(), "k"));
        assertTrue(exNoDetail.getMessage().contains("至少需要一条文件明细"));

        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_PENDING_USE));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.register(20L, new SealApplicationActionRequest(), "k"));
        assertTrue(exStatus.getMessage().contains("仅 DRAFT 状态的用印申请可登记"));

        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(detailMapper.selectCount(any())).thenReturn(1L);
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_DISABLED));
        ServiceException exSeal = assertThrows(ServiceException.class,
                () -> service.register(20L, new SealApplicationActionRequest(), "k"));
        assertTrue(exSeal.getMessage().contains("仅 ACTIVE 状态印章可用于用印申请"));

        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        SealApplicationActionRequest badResult = new SealApplicationActionRequest();
        badResult.setUsageResult("BAD");
        ServiceException exResult = assertThrows(ServiceException.class, () -> service.register(20L, badResult, "k"));
        assertTrue(exResult.getMessage().contains("用印结果不合法"));
    }

    @Test
    void startUse_and_completeUse_enforceStatusOrder() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_PENDING_USE));
        service.startUse(20L, new SealApplicationActionRequest(), "k");
        verify(txService).startUse(any(SealApplication.class), any(SealUsageRecord.class), isNull(),
                eq(operator), eq("k"), anyString());

        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        ServiceException exStart = assertThrows(ServiceException.class,
                () -> service.startUse(20L, new SealApplicationActionRequest(), "k"));
        assertTrue(exStart.getMessage().contains("仅 PENDING_USE 状态的用印申请可开始用印"));

        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_IN_USE));
        service.completeUse(20L, new SealApplicationActionRequest(), "k");
        verify(txService).completeUse(any(SealApplication.class), any(SealUsageRecord.class), isNull(),
                eq(operator), eq("k"), anyString());

        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_PENDING_USE));
        ServiceException exComplete = assertThrows(ServiceException.class,
                () -> service.completeUse(20L, new SealApplicationActionRequest(), "k"));
        assertTrue(exComplete.getMessage().contains("仅 IN_USE 状态的用印申请可完成用印"));
    }

    @Test
    void cancel_allowsActiveBusinessStatesButBlocksTerminal() {
        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_PENDING_USE));
        SealApplicationActionRequest action = new SealApplicationActionRequest();
        action.setReason("不再用印");
        service.cancel(20L, action, "k");
        verify(txService).cancel(any(SealApplication.class), eq("不再用印"), eq(operator), eq("k"), anyString());

        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_COMPLETED));
        ServiceException exCompleted = assertThrows(ServiceException.class,
                () -> service.cancel(20L, action, "k"));
        assertTrue(exCompleted.getMessage().contains("当前状态不可取消用印申请：COMPLETED"));

        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_CANCELLED));
        ServiceException exCancelled = assertThrows(ServiceException.class,
                () -> service.cancel(20L, action, "k"));
        assertTrue(exCancelled.getMessage().contains("当前状态不可取消用印申请：CANCELLED"));
    }

    @Test
    void draftAttachments_canOnlyBeAddedOrRemovedInDraft() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(txService.addApplicationFile(any(SealApplication.class), eq(301L),
                eq(operator), eq("k"), anyString())).thenReturn(77L);
        SealApplicationFileRequest add = new SealApplicationFileRequest();
        add.setFileId(301L);
        assertEquals("77", service.addFile(20L, add, "k"));
        verify(fileSupport).requireUploadFile(301L);

        SealApplicationFileRequest remove = new SealApplicationFileRequest();
        remove.setRelationId(77L);
        service.removeFile(20L, remove, "k");
        verify(txService).removeApplicationFile(any(SealApplication.class), eq(77L), eq(operator), eq("k"),
                anyString());

        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_COMPLETED));
        ServiceException exAdd = assertThrows(ServiceException.class, () -> service.addFile(20L, add, "k"));
        assertTrue(exAdd.getMessage().contains("仅草稿状态的用印申请可修改"));
        ServiceException exRemove = assertThrows(ServiceException.class, () -> service.removeFile(20L, remove, "k"));
        assertTrue(exRemove.getMessage().contains("仅草稿状态的用印申请可修改"));
    }

    @Test
    void idempotentReplaySkipsCreateAndActions() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(66L);
        SealApplicationUpsertRequest request = requestWith(detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR"));
        assertEquals("66", service.create(request, "k"));
        verify(txService, never()).create(any(), any(), any(), any(), any());
        service.register(20L, new SealApplicationActionRequest(), "k");
        service.startUse(20L, new SealApplicationActionRequest(), "k");
        service.completeUse(20L, new SealApplicationActionRequest(), "k");
        service.cancel(20L, new SealApplicationActionRequest(), "k");
        verify(applicationMapper, never()).selectOne(any());
        verify(txService, never()).register(any(), any(), any(), any(), any(), any());
        verifyNoInteractions(historyService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void register_writesSealHistoryWithStatusPair() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(detailMapper.selectCount(any())).thenReturn(2L);
        SealApplicationActionRequest action = new SealApplicationActionRequest();
        action.setReason("登记说明");
        service.register(20L, action, "k");

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_SUBMIT), before.capture(), after.capture(),
                eq("登记说明"), eq(2L));
        assertTrue(before.getValue().contains("\"applicationStatus\":\"DRAFT\""), before.getValue());
        assertTrue(after.getValue().contains("\"applicationStatus\":\"PENDING_USE\""), after.getValue());
        assertTrue(after.getValue().contains("\"applicationNo\":\"ADM-SA-000001\""), after.getValue());
    }

    @Test
    @SuppressWarnings("unchecked")
    void startUse_and_completeUse_and_cancel_writeMatchingChangeTypes() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_PENDING_USE));
        service.startUse(20L, new SealApplicationActionRequest(), "k");
        ArgumentCaptor<String> startAfter = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_TRANSFER), any(), startAfter.capture(), any(), eq(2L));
        assertTrue(startAfter.getValue().contains("\"applicationStatus\":\"IN_USE\""), startAfter.getValue());

        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_IN_USE));
        service.completeUse(20L, new SealApplicationActionRequest(), "k");
        ArgumentCaptor<String> completeAfter = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_CLOSE), any(), completeAfter.capture(), any(), eq(2L));
        assertTrue(completeAfter.getValue().contains("\"applicationStatus\":\"COMPLETED\""),
                completeAfter.getValue());

        when(applicationMapper.selectOne(any())).thenReturn(
                application(20L, SealApplicationConstants.APP_PENDING_USE));
        SealApplicationActionRequest cancel = new SealApplicationActionRequest();
        cancel.setReason("申请作废");
        service.cancel(20L, cancel, "k");
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_CANCEL), any(), any(), eq("申请作废"), eq(2L));
    }

    @Test
    @SuppressWarnings("unchecked")
    void update_writesSealHistoryWithBeforeAfterDiff() {
        SealApplication draft = application(20L, SealApplicationConstants.APP_DRAFT);
        when(applicationMapper.selectOne(any())).thenReturn(draft);
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(detailMapper.selectList(any())).thenReturn(Collections.singletonList(existingDetail(7L)));

        SealApplicationDetailInput kept = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        kept.setId(7L);
        kept.setDocumentFileRelationId(900L);
        SealApplicationUpsertRequest updateRequest = requestWith(kept);
        updateRequest.setId(20L);
        updateRequest.setReason("变更后的事由");
        updateRequest.setRemark("变更备注");
        service.update(updateRequest, "k");

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(),
                isNull(), eq(2L));
        assertTrue(before.getValue().contains("\"reason\":\"合同用印\""), before.getValue());
        assertTrue(before.getValue().contains("\"applicationStatus\":\"DRAFT\""), before.getValue());
        assertFalse(before.getValue().contains("变更后的事由"), before.getValue());
        assertFalse(before.getValue().contains("变更备注"), before.getValue());
        assertTrue(after.getValue().contains("\"reason\":\"变更后的事由\""), after.getValue());
        assertTrue(after.getValue().contains("\"remark\":\"变更备注\""), after.getValue());
        assertTrue(after.getValue().contains("\"applicationNo\":\"ADM-SA-000001\""), after.getValue());
        assertTrue(after.getValue().contains("\"applicationStatus\":\"DRAFT\""), after.getValue());
    }

    @Test
    @SuppressWarnings("unchecked")
    void create_writesSealHistoryWithCreatedId() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(txService.create(any(SealApplication.class), any(List.class), eq(operator), eq("k"), anyString()))
                .thenAnswer(invocation -> {
                    SealApplication saved = invocation.getArgument(0);
                    saved.setApplicationNo("ADM-SA-000001");
                    saved.setApplicationStatus(SealApplicationConstants.APP_DRAFT);
                    return 88L;
                });
        service.create(requestWith(detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR")), "k");

        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(88L),
                eq(AffairHistoryConstants.CHANGE_CREATE), isNull(), after.capture(), isNull(), eq(2L));
        assertTrue(after.getValue().contains("\"sealId\":\"50\""), after.getValue());
        assertTrue(after.getValue().contains("\"reason\":\"合同用印\""), after.getValue());
        assertTrue(after.getValue().contains("\"applicationNo\":\"ADM-SA-000001\""), after.getValue());
        assertTrue(after.getValue().contains("\"applicationStatus\":\"DRAFT\""), after.getValue());
    }

    @Test
    @SuppressWarnings("unchecked")
    void historyFailureThenIdempotentReplayDoesNotBackfillHistory() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(txService.create(any(SealApplication.class), any(List.class), eq(operator), eq("k"), anyString()))
                .thenReturn(88L);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null, 88L);
        doThrow(new IllegalStateException("历史表不可用")).when(historyService).record(any(), any(), any(),
                any(), any(), any(), any());

        SealApplicationUpsertRequest request = requestWith(detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR"));
        assertEquals("88", service.create(request, "k"));
        assertEquals("88", service.create(request, "k"));

        verify(txService, times(1)).create(any(SealApplication.class), any(List.class), eq(operator), eq("k"),
                anyString());
        verify(historyService, times(1)).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(88L),
                eq(AffairHistoryConstants.CHANGE_CREATE), isNull(), anyString(), isNull(), eq(2L));
    }

    @Test
    @SuppressWarnings("unchecked")
    void historyFailureKeepsMainFlowAndLogsWarn() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(detailMapper.selectCount(any())).thenReturn(1L);
        doThrow(new IllegalStateException("历史表不可用")).when(historyService).record(any(), any(), any(),
                any(), any(), any(), any());

        assertDoesNotThrow(() -> service.register(20L, new SealApplicationActionRequest(), "k"));
        verify(txService).register(any(SealApplication.class), any(SealUsageRecord.class), any(),
                eq(operator), eq("k"), anyString());
    }
}
