package com.bory.gad.affair.seal;

import com.bory.common.support.AuditTrail;
import com.bory.common.support.BusinessNumberGenerator;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * R8-GAD-1 用印申请历史快照/附件留痕与明细级审计测试。
 * 覆盖创建/更新快照包含明细、附件增删写业务历史、空值安全及明细创建/更新/删除/到期改期留痕。
 */
class SealApplicationHistorySnapshotTest extends Affair2BGuardTestBase {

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
        app.setRemark("旧备注");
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
        SealApplicationDetail detail = new SealApplicationDetail();
        detail.setId(id);
        detail.setApplicationId(20L);
        detail.setCounterpartyName("甲方公司");
        detail.setDocumentType("采购合同");
        detail.setDocumentAmount(new BigDecimal("100.00"));
        detail.setCurrencyCode("USD");
        detail.setStartDate(LocalDate.of(2026, 1, 1));
        detail.setContractTerm(1);
        detail.setContractTermUnit("YEAR");
        detail.setExpiryDate(LocalDate.of(2027, 1, 1));
        detail.setExpiryManualFlag(0);
        detail.setDocumentFileRelationId(900L);
        detail.setRemark("原明细备注");
        detail.setSortOrder(0);
        return detail;
    }

    private FileRelationRecordVO fileRow(long relationId, long fileId, String originalName, String category) {
        FileRelationRecordVO row = new FileRelationRecordVO();
        row.setRelationId(relationId);
        row.setFileId(fileId);
        row.setOriginalName(originalName);
        row.setFileCategory(category);
        row.setBusinessType(SealApplicationConstants.FILE_BIZ_APPLICATION);
        row.setBusinessId(20L);
        row.setAttachmentType(SealApplicationConstants.ATTACH_SEAL_APPLICATION_ATTACHMENT);
        row.setRelationStatus("ACTIVE");
        return row;
    }

    @Test
    void create_afterSnapshotIncludesCreatedDetails() {
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(txService.create(any(SealApplication.class), any(java.util.List.class), eq(operator), eq("k"),
                anyString())).thenReturn(88L);
        SealApplicationDetailInput input = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        input.setExpiryDate(LocalDate.of(2026, 6, 1));
        input.setExpiryOverrideReason("按补充协议约定");
        SealApplicationUpsertRequest request = requestWith(input);

        assertEquals("88", service.create(request, "k"));

        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(88L),
                eq(AffairHistoryConstants.CHANGE_CREATE), isNull(), after.capture(), isNull(), eq(2L));
        String json = after.getValue();
        assertTrue(json.contains("\"details\":[{"), json);
        assertTrue(json.contains("\"counterpartyName\":\"甲方公司\""), json);
        assertTrue(json.contains("\"documentType\":\"采购合同\""), json);
        assertTrue(json.contains("\"documentAmount\":\"100.00\""), json);
        assertTrue(json.contains("\"currencyCode\":\"USD\""), json);
        assertTrue(json.contains("\"startDate\":\"2026-01-01\""), json);
        assertTrue(json.contains("\"expiryDate\":\"2026-06-01\""), json);
        assertTrue(json.contains("\"expiryManualFlag\":1"), json);
        assertTrue(json.contains("\"expiryOverrideReason\":\"明细["), json);
        assertTrue(json.contains("手工调整到期日：按补充协议约定"), json);
        assertTrue(json.contains("\"expiryChangeFrom\":\"2027-01-01\""), json);
        assertTrue(json.contains("\"applicationFiles\":[]"), json);
    }

    @Test
    void update_beforeAndAfterSnapshotsIncludeDetailChangesAndApplicationFiles() {
        SealApplication draft = application(20L, SealApplicationConstants.APP_DRAFT);
        when(applicationMapper.selectOne(any())).thenReturn(draft);
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        SealApplicationDetail existing = existingDetail(7L);
        when(detailMapper.selectList(any())).thenReturn(Collections.singletonList(existing));
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L))
                .thenReturn(Collections.singletonList(fileRow(777L, 888L, "申请附件.pdf", "CONTRACT")));

        SealApplicationDetailInput changed = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        changed.setId(7L);
        changed.setCounterpartyName("甲方公司（变更）");
        changed.setDocumentAmount(new BigDecimal("120.50"));
        changed.setExpiryDate(LocalDate.of(2026, 6, 1));
        changed.setExpiryOverrideReason("协商改期");
        changed.setDocumentFileRelationId(900L);
        changed.setRemark("新明细备注");
        changed.setSortOrder(2);
        SealApplicationUpsertRequest request = requestWith(changed);
        request.setId(20L);
        request.setUseTime(LocalDateTime.of(2026, 12, 21, 9, 0));
        request.setReason("合同用印-变更");
        request.setRemark("新备注");

        service.update(request, "k");

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(), isNull(), eq(2L));

        String beforeJson = before.getValue();
        assertTrue(beforeJson.contains("\"applicationNo\":\"ADM-SA-000001\""), beforeJson);
        assertTrue(beforeJson.contains("\"useTime\":\"2026-12-20 10:00:00\""), beforeJson);
        assertTrue(beforeJson.contains("\"details\":[{"), beforeJson);
        assertTrue(beforeJson.contains("\"id\":\"7\""), beforeJson);
        assertTrue(beforeJson.contains("\"counterpartyName\":\"甲方公司\""), beforeJson);
        assertTrue(beforeJson.contains("\"documentAmount\":\"100.00\""), beforeJson);
        assertTrue(beforeJson.contains("\"expiryDate\":\"2027-01-01\""), beforeJson);
        assertTrue(beforeJson.contains("\"expiryManualFlag\":0"), beforeJson);
        assertTrue(beforeJson.contains("\"documentFileRelationId\":\"900\""), beforeJson);
        assertTrue(beforeJson.contains("\"remark\":\"原明细备注\""), beforeJson);
        assertTrue(beforeJson.contains("\"applicationFiles\":[{\"relationId\":\"777\",\"fileId\":\"888\""),
                beforeJson);
        assertTrue(beforeJson.contains("\"applicationFileRelationIds\":[\"777\"]"), beforeJson);
        assertFalse(beforeJson.contains("甲方公司（变更）"), beforeJson);

        String afterJson = after.getValue();
        assertTrue(afterJson.contains("\"sealId\":\"50\""), afterJson);
        assertTrue(afterJson.contains("\"useTime\":\"2026-12-21 09:00:00\""), afterJson);
        assertTrue(afterJson.contains("\"reason\":\"合同用印-变更\""), afterJson);
        assertTrue(afterJson.contains("\"remark\":\"新备注\""), afterJson);
        assertTrue(afterJson.contains("\"counterpartyName\":\"甲方公司（变更）\""), afterJson);
        assertTrue(afterJson.contains("\"documentAmount\":\"120.50\""), afterJson);
        assertTrue(afterJson.contains("\"expiryDate\":\"2026-06-01\""), afterJson);
        assertTrue(afterJson.contains("\"expiryManualFlag\":1"), afterJson);
        assertTrue(afterJson.contains("\"expiryOverrideReason\":\"明细[7] 手工调整到期日：协商改期\""),
                afterJson);
        assertTrue(afterJson.contains("\"expiryChangeFrom\":\"2027-01-01\""), afterJson);
        assertTrue(afterJson.contains("\"documentFileRelationId\":\"900\""), afterJson);
        assertTrue(afterJson.contains("\"remark\":\"新明细备注\""), afterJson);
        assertTrue(afterJson.contains("\"sortOrder\":2"), afterJson);
        assertTrue(afterJson.contains("\"applicationFileRelationIds\":[\"777\"]"), afterJson);
    }

    @Test
    void addFile_recordsUpdateHistoryWithAttachmentRelationSummary() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(detailMapper.selectList(any())).thenReturn(Collections.singletonList(existingDetail(7L)));
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L))
                .thenReturn(Collections.singletonList(fileRow(500L, 501L, "旧附件.pdf", "CONTRACT")));
        when(txService.addApplicationFile(any(SealApplication.class), eq(301L), eq(operator), eq("k"),
                anyString())).thenReturn(77L);
        SealApplicationFileRequest add = new SealApplicationFileRequest();
        add.setFileId(301L);
        add.setFileCategory("document");

        assertEquals("77", service.addFile(20L, add, "k"));

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(),
                reason.capture(), eq(2L));
        assertEquals("新增附件关系：relationId=77，fileId=301", reason.getValue());
        assertTrue(before.getValue().contains("\"applicationFileRelationIds\":[\"500\"]"), before.getValue());
        assertTrue(before.getValue().contains("\"originalName\":\"旧附件.pdf\""), before.getValue());
        assertTrue(before.getValue().contains("\"documentFileRelationId\":\"900\""), before.getValue());
        assertFalse(before.getValue().contains("\"relationId\":\"77\""), before.getValue());

        String afterJson = after.getValue();
        assertTrue(afterJson.contains("\"applicationFileRelationIds\":[\"77\",\"500\"]"), afterJson);
        assertTrue(afterJson.contains("\"relationId\":\"77\",\"fileId\":\"301\""), afterJson);
        assertTrue(afterJson.contains("\"attachmentType\":\"SEAL_APPLICATION_ATTACHMENT\""), afterJson);
        assertTrue(afterJson.contains("\"fileCategory\":\"DOCUMENT\""), afterJson);
        assertTrue(afterJson.contains("\"relationStatus\":\"ACTIVE\""), afterJson);
        assertTrue(afterJson.contains("\"documentFileRelationId\":\"900\""), afterJson);
        assertTrue(afterJson.contains("\"details\":[{"), afterJson);
    }

    @Test
    void removeFile_recordsUpdateHistoryAndExcludesRemovedApplicationFile() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(detailMapper.selectList(any())).thenReturn(Collections.singletonList(existingDetail(7L)));
        FileRelationRecordVO appFile = fileRow(77L, 301L, "申请附件.pdf", "DOCUMENT");
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L))
                .thenReturn(Collections.singletonList(appFile));
        when(fileSupport.findActive(77L)).thenReturn(appFile);
        SealApplicationFileRequest remove = new SealApplicationFileRequest();
        remove.setRelationId(77L);

        service.removeFile(20L, remove, "k");

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(),
                reason.capture(), eq(2L));
        assertEquals("移除附件关系：relationId=77，fileId=301", reason.getValue());
        assertTrue(before.getValue().contains("\"applicationFileRelationIds\":[\"77\"]"), before.getValue());
        assertTrue(before.getValue().contains("\"fileId\":\"301\""), before.getValue());
        assertTrue(before.getValue().contains("\"documentFileRelationId\":\"900\""), before.getValue());

        String afterJson = after.getValue();
        assertTrue(afterJson.contains("\"applicationFileRelationIds\":[]"), afterJson);
        assertTrue(afterJson.contains("\"applicationFiles\":[]"), afterJson);
        assertFalse(afterJson.contains("\"relationId\":\"77\""), afterJson);
        assertTrue(afterJson.contains("\"documentFileRelationId\":\"900\""), afterJson);
    }

    @Test
    void removeFile_detailRelationIsDetachedInAfterSnapshot() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(detailMapper.selectList(any())).thenReturn(Collections.singletonList(existingDetail(7L)));
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L))
                .thenReturn(Collections.emptyList());
        FileRelationRecordVO detailFile = fileRow(900L, 401L, "明细附件.pdf", "CONTRACT");
        detailFile.setBusinessType(SealApplicationConstants.FILE_BIZ_APPLICATION_DETAIL);
        when(fileSupport.findActive(900L)).thenReturn(detailFile);
        SealApplicationFileRequest remove = new SealApplicationFileRequest();
        remove.setRelationId(900L);

        service.removeFile(20L, remove, "k");

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(),
                reason.capture(), eq(2L));
        assertEquals("移除附件关系：relationId=900，fileId=401", reason.getValue());
        assertTrue(before.getValue().contains("\"documentFileRelationId\":\"900\""), before.getValue());
        String afterJson = after.getValue();
        assertTrue(afterJson.contains("\"documentFileRelationId\":null"), afterJson);
        assertFalse(afterJson.contains("\"documentFileRelationId\":\"900\""), afterJson);
    }

    @Test
    void update_handlesNullDetailsAndNullFileSummary() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(detailMapper.selectList(any())).thenReturn(null);
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L)).thenReturn(null);
        SealApplicationDetailInput fresh = detailInput("USD", LocalDate.of(2026, 1, 1), 1, "YEAR");
        SealApplicationUpsertRequest request = requestWith(fresh);
        request.setId(20L);

        assertDoesNotThrow(() -> service.update(request, "k"));

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(), isNull(), eq(2L));
        assertTrue(before.getValue().contains("\"details\":[]"), before.getValue());
        assertTrue(before.getValue().contains("\"applicationFiles\":[]"), before.getValue());
        assertTrue(before.getValue().contains("\"applicationFileRelationIds\":[]"), before.getValue());
        assertTrue(after.getValue().contains("\"counterpartyName\":\"甲方公司\""), after.getValue());
        assertTrue(after.getValue().contains("\"expiryDate\":\"2027-01-01\""), after.getValue());
    }

    @Test
    void addFile_handlesNullDetailsAndFilesAndBuildsSyntheticAttachmentSummary() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(detailMapper.selectList(any())).thenReturn(null);
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L)).thenReturn(null);
        when(txService.addApplicationFile(any(SealApplication.class), eq(301L), eq(operator), eq("k"),
                anyString())).thenReturn(77L);
        SealApplicationFileRequest add = new SealApplicationFileRequest();
        add.setFileId(301L);

        assertEquals("77", service.addFile(20L, add, "k"));

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(), any(), eq(2L));
        assertTrue(before.getValue().contains("\"details\":[]"), before.getValue());
        assertTrue(before.getValue().contains("\"applicationFileRelationIds\":[]"), before.getValue());
        assertTrue(after.getValue().contains("\"details\":[]"), after.getValue());
        assertTrue(after.getValue().contains("\"applicationFileRelationIds\":[\"77\"]"), after.getValue());
        assertTrue(after.getValue().contains("\"relationId\":\"77\",\"fileId\":\"301\""), after.getValue());
    }

    @Test
    void removeFile_handlesNullDetailsFilesAndLookupFailure() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(detailMapper.selectList(any())).thenReturn(null);
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L)).thenReturn(null);
        when(fileSupport.findActive(900L)).thenThrow(new IllegalStateException("dms unavailable"));
        SealApplicationFileRequest remove = new SealApplicationFileRequest();
        remove.setRelationId(900L);

        assertDoesNotThrow(() -> service.removeFile(20L, remove, "k"));

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_UPDATE), before.capture(), after.capture(),
                reason.capture(), eq(2L));
        assertEquals("移除附件关系：relationId=900", reason.getValue());
        assertTrue(before.getValue().contains("\"details\":[]"), before.getValue());
        assertTrue(after.getValue().contains("\"details\":[]"), after.getValue());
        assertTrue(after.getValue().contains("\"applicationFileRelationIds\":[]"), after.getValue());
    }

    @Test
    void register_handlesNullDetailsAndFilesInHistorySnapshot() {
        when(applicationMapper.selectOne(any())).thenReturn(application(20L, SealApplicationConstants.APP_DRAFT));
        when(sealMapper.selectById(50L)).thenReturn(seal(50L, SealConstants.STATUS_ACTIVE));
        when(detailMapper.selectCount(any())).thenReturn(1L);
        when(detailMapper.selectList(any())).thenReturn(null);
        when(fileSupport.listActive(SealApplicationConstants.FILE_BIZ_APPLICATION, 20L)).thenReturn(null);

        assertDoesNotThrow(() -> service.register(20L, new com.bory.gad.affair.seal.dto.SealApplicationActionRequest(),
                "k"));

        ArgumentCaptor<String> before = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> after = ArgumentCaptor.forClass(String.class);
        verify(historyService).record(eq(AffairHistoryConstants.BUSINESS_SEAL), eq(20L),
                eq(AffairHistoryConstants.CHANGE_SUBMIT), before.capture(), after.capture(), isNull(), eq(2L));
        assertTrue(before.getValue().contains("\"applicationStatus\":\"DRAFT\""), before.getValue());
        assertTrue(before.getValue().contains("\"details\":[]"), before.getValue());
        assertTrue(before.getValue().contains("\"applicationFiles\":[]"), before.getValue());
        assertTrue(after.getValue().contains("\"applicationStatus\":\"PENDING_USE\""), after.getValue());
    }

    @Test
    void txCreate_logsDetailCreateAndExpiryOverrideAudit() {
        AuditTrail auditTrail = mock(AuditTrail.class);
        BusinessNumberGenerator numberGenerator = mock(BusinessNumberGenerator.class);
        when(numberGenerator.next(eq(SealApplicationConstants.NUMBER_RULE_APPLICATION), isNull()))
                .thenReturn("ADM-SA-000001");
        doAnswer(invocation -> {
            SealApplication app = invocation.getArgument(0);
            app.setId(20L);
            return 1;
        }).when(applicationMapper).insert(any(SealApplication.class));
        SealApplicationTxService localTx = new SealApplicationTxService(applicationMapper, detailMapper,
                usageMapper, fileSupport, numberGenerator, auditTrail, idempotencyGuard);

        SealApplicationDetail detail = existingDetail(700L);
        detail.setExpiryManualFlag(1);
        detail.setExpiryDate(LocalDate.of(2027, 6, 1));
        detail.setExpiryOverrideReason("明细[700] 手工调整到期日：协商改期");
        detail.setExpiryChangeFrom("2027-01-01");
        SealApplication app = new SealApplication();
        app.setSealId(50L);
        app.setApplicantEmployeeId(100L);
        app.setDepartmentId(30L);
        app.setUseTime(LocalDateTime.of(2026, 12, 20, 10, 0));
        app.setReason("合同用印");

        localTx.create(app, Collections.singletonList(detail), operator, "k", "fp");

        ArgumentCaptor<String> createReason = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(SealApplicationConstants.BIZ_APPLICATION), eq(20L),
                eq(SealApplicationConstants.DIM_FIELD_CHANGE), isNull(), eq("700"),
                eq(SealApplicationConstants.ACTION_DETAIL_CREATE), eq(operator), createReason.capture());
        assertTrue(createReason.getValue().contains("新增明细[700]"), createReason.getValue());
        assertTrue(createReason.getValue().contains("甲方公司"), createReason.getValue());
        assertTrue(createReason.getValue().contains("2027-06-01"), createReason.getValue());
        verify(auditTrail).logStatus(eq(SealApplicationConstants.BIZ_APPLICATION), eq(20L),
                eq(SealApplicationConstants.DIM_FIELD_CHANGE), eq("2027-01-01"), eq("2027-06-01"),
                eq(SealApplicationConstants.ACTION_EXPIRY_OVERRIDE), eq(operator),
                eq("明细[700] 手工调整到期日：协商改期"));
    }

    @Test
    void txUpdate_logsDetailUpdateDeleteAndExpiryOverrideAudit() {
        AuditTrail auditTrail = mock(AuditTrail.class);
        BusinessNumberGenerator numberGenerator = mock(BusinessNumberGenerator.class);
        SealApplicationTxService localTx = new SealApplicationTxService(applicationMapper, detailMapper,
                usageMapper, fileSupport, numberGenerator, auditTrail, idempotencyGuard);
        when(applicationMapper.update(isNull(), any())).thenReturn(1);
        when(detailMapper.update(isNull(), any())).thenReturn(1);
        when(detailMapper.selectById(7L)).thenReturn(existingDetail(7L));

        SealApplication current = application(20L, SealApplicationConstants.APP_DRAFT);
        SealApplication patch = new SealApplication();
        patch.setId(20L);
        patch.setSealId(50L);
        patch.setApplicantEmployeeId(100L);
        patch.setDepartmentId(30L);
        patch.setUseTime(LocalDateTime.of(2026, 12, 21, 9, 0));
        patch.setReason("合同用印-变更");
        patch.setRemark("新备注");

        SealApplicationDetail updated = new SealApplicationDetail();
        updated.setId(7L);
        updated.setCounterpartyName("甲方公司（变更）");
        updated.setDocumentType("采购合同");
        updated.setDocumentAmount(new BigDecimal("120.50"));
        updated.setCurrencyCode("USD");
        updated.setStartDate(LocalDate.of(2026, 1, 1));
        updated.setContractTerm(1);
        updated.setContractTermUnit("YEAR");
        updated.setExpiryDate(LocalDate.of(2026, 6, 1));
        updated.setExpiryManualFlag(1);
        updated.setDocumentFileRelationId(900L);
        updated.setRemark("新明细备注");
        updated.setSortOrder(1);
        updated.setExpiryOverrideReason("明细[7] 手工调整到期日：协商改期");
        updated.setExpiryChangeFrom("2027-01-01");

        SealApplicationDetail removed = new SealApplicationDetail();
        removed.setId(8L);
        removed.setApplicationId(20L);
        removed.setCounterpartyName("乙方公司");
        removed.setDocumentType("服务合同");
        removed.setDocumentAmount(new BigDecimal("50.00"));
        removed.setCurrencyCode("CNY");
        removed.setExpiryDate(LocalDate.of(2026, 12, 31));

        localTx.update(current, patch, Collections.singletonList(updated),
                Collections.singleton(7L), Collections.singletonList(removed), operator, "k", "fp");

        ArgumentCaptor<String> updateReason = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(SealApplicationConstants.BIZ_APPLICATION), eq(20L),
                eq(SealApplicationConstants.DIM_FIELD_CHANGE), eq("7"), eq("7"),
                eq(SealApplicationConstants.ACTION_DETAIL_UPDATE), eq(operator), updateReason.capture());
        assertTrue(updateReason.getValue().contains("修改明细[7]"), updateReason.getValue());
        assertTrue(updateReason.getValue().contains("counterpartyName: 甲方公司 -> 甲方公司（变更）"),
                updateReason.getValue());
        assertTrue(updateReason.getValue().contains("documentAmount: 100.00 -> 120.50"),
                updateReason.getValue());
        assertTrue(updateReason.getValue().contains("expiryDate: 2027-01-01 -> 2026-06-01"),
                updateReason.getValue());

        ArgumentCaptor<String> deleteReason = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(SealApplicationConstants.BIZ_APPLICATION), eq(20L),
                eq(SealApplicationConstants.DIM_FIELD_CHANGE), eq("8"), isNull(),
                eq(SealApplicationConstants.ACTION_DETAIL_DELETE), eq(operator), deleteReason.capture());
        assertTrue(deleteReason.getValue().contains("删除明细[8]"), deleteReason.getValue());
        assertTrue(deleteReason.getValue().contains("乙方公司"), deleteReason.getValue());

        verify(auditTrail).logStatus(eq(SealApplicationConstants.BIZ_APPLICATION), eq(20L),
                eq(SealApplicationConstants.DIM_FIELD_CHANGE), eq("2027-01-01"), eq("2026-06-01"),
                eq(SealApplicationConstants.ACTION_EXPIRY_OVERRIDE), eq(operator),
                eq("明细[7] 手工调整到期日：协商改期"));
    }
}
