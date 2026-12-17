package com.bory.gad.affair.lostfound;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.AffairTestSupport;
import com.bory.gad.affair.lostfound.constants.LostFoundConstants;
import com.bory.gad.affair.lostfound.domain.LostFoundClaim;
import com.bory.gad.affair.lostfound.domain.LostFoundRecord;
import com.bory.gad.affair.lostfound.dto.LostFoundActionRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundClaimRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundRecordUpsertRequest;
import com.bory.gad.affair.lostfound.mapper.LostFoundClaimMapper;
import com.bory.gad.affair.lostfound.mapper.LostFoundRecordMapper;
import com.bory.gad.affair.lostfound.service.impl.LostFoundServiceImpl;
import com.bory.gad.affair.lostfound.service.impl.LostFoundTxService;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 失物招领：记录类型/分类/保管期限校验、登记后仅 REGISTERED 可改、入库需保管地点或保管人、
 * 移交/销毁/关闭状态与保管期限守卫、认领提交唯一进行中、核验/审核/交付/确认/取消角色分离与双表联动。
 */
class LostFoundGuardTest extends BaseGuardTestBase {

    private LostFoundTxService txService;

    private LostFoundRecordMapper recordMapper;

    private LostFoundClaimMapper claimMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private LostFoundServiceImpl service;

    @BeforeAll
    static void initTables() {
        AffairTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(LostFoundTxService.class);
        recordMapper = mock(LostFoundRecordMapper.class);
        claimMapper = mock(LostFoundClaimMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new LostFoundServiceImpl(txService, recordMapper, claimMapper, idempotencyGuard,
                companyScopeResolver, numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(LostFoundConstants.NUMBER_RECORD, 1L)).thenReturn("GAD-LF-000001");
        when(numberGenerator.next(LostFoundConstants.NUMBER_CLAIM, 1L)).thenReturn("GAD-LC-000001");
    }

    private LostFoundRecordUpsertRequest createRequest() {
        LostFoundRecordUpsertRequest request = new LostFoundRecordUpsertRequest();
        request.setCompanyId(1L);
        request.setRecordType("FOUND");
        request.setItemCategory("ELECTRONIC");
        request.setItemName("手机");
        return request;
    }

    private LostFoundRecord recordEntity(long id, String itemStatus) {
        return recordEntity(id, itemStatus, LostFoundConstants.RECORD_TYPE_FOUND);
    }

    private LostFoundRecord recordEntity(long id, String itemStatus, String recordType) {
        LostFoundRecord record = new LostFoundRecord();
        record.setId(id);
        record.setCompanyId(1L);
        record.setRecordNo("GAD-LF-000001");
        record.setRecordType(recordType);
        record.setItemCategory("ELECTRONIC");
        record.setItemName("手机");
        record.setReportedBy(2L);
        record.setItemStatus(itemStatus);
        return record;
    }

    private LostFoundClaim claimEntity(long id, String claimStatus, long claimantId) {
        LostFoundClaim claim = new LostFoundClaim();
        claim.setId(id);
        claim.setCompanyId(1L);
        claim.setClaimNo("GAD-LC-000001");
        claim.setLostFoundId(10L);
        claim.setClaimantEmployeeId(claimantId);
        claim.setClaimantName("张三");
        claim.setClaimDescription("锁屏壁纸为我本人");
        claim.setIdentityVerified(0);
        claim.setClaimStatus(claimStatus);
        claim.setReviewResult(LostFoundConstants.REVIEW_PENDING);
        claim.setClaimantConfirmed(0);
        return claim;
    }

    private LostFoundClaimRequest claimRequest() {
        LostFoundClaimRequest request = new LostFoundClaimRequest();
        request.setCompanyId(1L);
        request.setLostFoundId(10L);
        request.setClaimantEmployeeId(5L);
        request.setClaimantName("张三");
        request.setClaimDescription("锁屏壁纸为我本人");
        return request;
    }

    private LostFoundActionRequest action(String reason) {
        LostFoundActionRequest request = new LostFoundActionRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void createRecord_validatesTypeCategoryAndRetention() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.createRecord(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        LostFoundRecordUpsertRequest badType = createRequest();
        badType.setRecordType("OTHER");
        ServiceException exType = assertThrows(ServiceException.class,
                () -> service.createRecord(badType, "k"));
        assertTrue(exType.getMessage().contains("失物类型不正确，仅支持 FOUND/LOST"));

        LostFoundRecordUpsertRequest badCategory = createRequest();
        badCategory.setItemCategory("FOOD");
        ServiceException exCategory = assertThrows(ServiceException.class,
                () -> service.createRecord(badCategory, "k"));
        assertTrue(exCategory.getMessage().contains("物品分类不正确"));

        LostFoundRecordUpsertRequest badRetention = createRequest();
        badRetention.setRetentionUntil(LocalDate.now().minusDays(1));
        ServiceException exRetention = assertThrows(ServiceException.class,
                () -> service.createRecord(badRetention, "k"));
        assertTrue(exRetention.getMessage().contains("保管期限截止日期必须晚于今天"));

        verify(txService, never()).createRecord(any(), any(), anyString(), anyString());
    }

    @Test
    void createRecord_generatesNoAndRegisters() {
        when(txService.createRecord(any(LostFoundRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(55L);
        LostFoundRecordUpsertRequest request = createRequest();
        request.setRecordType("found");
        request.setItemCategory("electronic");
        request.setRetentionUntil(LocalDate.now().plusDays(30));

        String result = service.createRecord(request, "k");

        assertEquals("55", result);
        ArgumentCaptor<LostFoundRecord> captor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).createRecord(captor.capture(), eq(operator), eq("k"), anyString());
        LostFoundRecord saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-LF-000001", saved.getRecordNo());
        assertEquals(LostFoundConstants.RECORD_TYPE_FOUND, saved.getRecordType());
        assertEquals("ELECTRONIC", saved.getItemCategory());
        assertEquals("手机", saved.getItemName());
        assertEquals(2L, saved.getReportedBy());
        assertEquals(LostFoundConstants.ITEM_STATUS_REGISTERED, saved.getItemStatus());
        assertNotNull(saved.getRetentionUntil());
    }

    @Test
    void updateRecord_rejectsNonRegistered() {
        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_STORED));
        LostFoundRecordUpsertRequest request = createRequest();
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateRecord(request, "k"));

        assertTrue(ex.getMessage().contains("仅已登记未入库的失物记录可修改"));
        verify(txService, never()).updateRecord(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void storeRecord_requiresCustodyAndTransitions() {
        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_REGISTERED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.storeRecord(1L, 10L, new LostFoundActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("保管地点和保管人至少填写一项"));
        verify(txService, never()).transitionRecord(any(), any(), anyString(), any(), anyString(), any(), any(),
                anyString(), anyString());

        LostFoundActionRequest request = new LostFoundActionRequest();
        request.setStorageLocationId(9L);
        request.setCustodianId(6L);

        service.storeRecord(1L, 10L, request, "k");

        ArgumentCaptor<LostFoundRecord> patchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).transitionRecord(eq(1L), eq(10L), eq(LostFoundConstants.ITEM_STATUS_REGISTERED),
                patchCaptor.capture(), eq(LostFoundConstants.ACTION_STORE), isNull(), eq(operator), eq("k"),
                anyString());
        LostFoundRecord patch = patchCaptor.getValue();
        assertEquals(LostFoundConstants.ITEM_STATUS_STORED, patch.getItemStatus());
        assertEquals(9L, patch.getStorageLocationId());
        assertEquals(6L, patch.getCustodianId());
        assertNotNull(patch.getStorageAt());
    }

    @Test
    void transferRecord_rejectsClaimPendingAndRequiresReason() {
        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING));

        ServiceException exPending = assertThrows(ServiceException.class,
                () -> service.transferRecord(1L, 10L, action("移交总仓"), "k"));
        assertTrue(exPending.getMessage().contains("该失物存在进行中的认领申请，不能移交"));

        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_STORED));
        ServiceException exReason = assertThrows(ServiceException.class,
                () -> service.transferRecord(1L, 10L, new LostFoundActionRequest(), "k"));
        assertTrue(exReason.getMessage().contains("移交原因不能为空"));

        service.transferRecord(1L, 10L, action("移交总仓"), "k");

        ArgumentCaptor<LostFoundRecord> patchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).transitionRecord(eq(1L), eq(10L), eq(LostFoundConstants.ITEM_STATUS_STORED),
                patchCaptor.capture(), eq(LostFoundConstants.ACTION_TRANSFER), eq("移交总仓"), eq(operator),
                eq("k"), anyString());
        assertEquals(LostFoundConstants.ITEM_STATUS_TRANSFERRED, patchCaptor.getValue().getItemStatus());
    }

    @Test
    void destroyRecord_guardsStateAndRetention() {
        LostFoundRecord stored = recordEntity(10L, LostFoundConstants.ITEM_STATUS_STORED);
        stored.setRetentionUntil(LocalDate.now().plusDays(1));
        when(txService.selectRecordInCompany(1L, 10L)).thenReturn(stored);

        ServiceException exRetention = assertThrows(ServiceException.class,
                () -> service.destroyRecord(1L, 10L, action("到期销毁"), "k"));
        assertTrue(exRetention.getMessage().contains("保管期限未到，不能销毁"));

        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_REGISTERED));
        ServiceException exState = assertThrows(ServiceException.class,
                () -> service.destroyRecord(1L, 10L, action("到期销毁"), "k"));
        assertTrue(exState.getMessage().contains("仅已入库保管的失物记录可销毁"));

        LostFoundRecord expired = recordEntity(10L, LostFoundConstants.ITEM_STATUS_STORED);
        expired.setRetentionUntil(LocalDate.now().minusDays(1));
        when(txService.selectRecordInCompany(1L, 10L)).thenReturn(expired);

        service.destroyRecord(1L, 10L, action("到期销毁"), "k");

        ArgumentCaptor<LostFoundRecord> patchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).transitionRecord(eq(1L), eq(10L), eq(LostFoundConstants.ITEM_STATUS_STORED),
                patchCaptor.capture(), eq(LostFoundConstants.ACTION_DESTROY), eq("到期销毁"), eq(operator),
                eq("k"), anyString());
        assertEquals(LostFoundConstants.ITEM_STATUS_DESTROYED, patchCaptor.getValue().getItemStatus());
    }

    @Test
    void closeRecord_checksClosableStatus() {
        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_STORED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.closeRecord(1L, 10L, null, "k"));
        assertTrue(ex.getMessage().contains("仅已认领、已归还、已移交或已销毁的失物记录可关闭"));

        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_CLAIMED));

        service.closeRecord(1L, 10L, action("归档"), "k");

        ArgumentCaptor<LostFoundRecord> patchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).transitionRecord(eq(1L), eq(10L), eq(LostFoundConstants.ITEM_STATUS_CLAIMED),
                patchCaptor.capture(), eq(LostFoundConstants.ACTION_CLOSE), eq("归档"), eq(operator), eq("k"),
                anyString());
        assertEquals(LostFoundConstants.ITEM_STATUS_CLOSED, patchCaptor.getValue().getItemStatus());
    }

    @Test
    void submitClaim_validatesAndBlocksDuplicateActiveClaim() {
        LostFoundClaimRequest badName = claimRequest();
        badName.setClaimantName("   ");
        ServiceException exName = assertThrows(ServiceException.class, () -> service.submitClaim(badName, "k"));
        assertTrue(exName.getMessage().contains("认领人姓名不能为空"));

        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_REGISTERED));
        ServiceException exState = assertThrows(ServiceException.class,
                () -> service.submitClaim(claimRequest(), "k"));
        assertTrue(exState.getMessage().contains("仅已入库保管的失物记录可提交认领"));

        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_STORED));
        when(claimMapper.selectCount(any())).thenReturn(1L);
        ServiceException exActive = assertThrows(ServiceException.class,
                () -> service.submitClaim(claimRequest(), "k"));
        assertTrue(exActive.getMessage().contains("该失物已有进行中的认领申请"));

        when(claimMapper.selectCount(any())).thenReturn(0L);
        when(txService.submitClaim(eq(1L), any(LostFoundRecord.class), any(LostFoundClaim.class), eq(operator),
                eq("k"), anyString())).thenReturn(66L);

        String result = service.submitClaim(claimRequest(), "k");

        assertEquals("66", result);
        ArgumentCaptor<LostFoundRecord> recordPatchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        ArgumentCaptor<LostFoundClaim> claimCaptor = ArgumentCaptor.forClass(LostFoundClaim.class);
        verify(txService).submitClaim(eq(1L), recordPatchCaptor.capture(), claimCaptor.capture(), eq(operator),
                eq("k"), anyString());
        assertEquals(LostFoundConstants.ITEM_STATUS_CLAIM_PENDING,
                recordPatchCaptor.getValue().getItemStatus());
        LostFoundClaim claim = claimCaptor.getValue();
        assertEquals("GAD-LC-000001", claim.getClaimNo());
        assertEquals(10L, claim.getLostFoundId());
        assertEquals(5L, claim.getClaimantEmployeeId());
        assertEquals(LostFoundConstants.CLAIM_STATUS_SUBMITTED, claim.getClaimStatus());
        assertEquals(LostFoundConstants.REVIEW_PENDING, claim.getReviewResult());
        assertEquals(0, claim.getIdentityVerified());
        assertEquals(0, claim.getClaimantConfirmed());
    }

    @Test
    void verifyClaim_rejectsClaimantThenVerifies() {
        LostFoundClaim selfClaim = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_SUBMITTED, 2L);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(selfClaim);

        ServiceException exSelf = assertThrows(ServiceException.class,
                () -> service.verifyClaim(1L, 20L, "证件一致", "k"));
        assertTrue(exSelf.getMessage().contains("核验人不能是认领人本人"));

        LostFoundClaim claim = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_SUBMITTED, 5L);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(claim);

        service.verifyClaim(1L, 20L, "证件一致", "k");

        ArgumentCaptor<LostFoundClaim> patchCaptor = ArgumentCaptor.forClass(LostFoundClaim.class);
        verify(txService).transitionClaim(eq(1L), eq(20L), eq(LostFoundConstants.CLAIM_STATUS_SUBMITTED),
                patchCaptor.capture(), eq(LostFoundConstants.ACTION_VERIFY), eq("证件一致"), eq(operator),
                eq("k"), anyString());
        LostFoundClaim patch = patchCaptor.getValue();
        assertEquals(LostFoundConstants.CLAIM_STATUS_VERIFIED, patch.getClaimStatus());
        assertEquals(1, patch.getIdentityVerified());
        assertEquals(2L, patch.getVerificationBy());
        assertNotNull(patch.getVerificationAt());
    }

    @Test
    void approveClaim_enforcesReviewerSeparationThenApproves() {
        LostFoundClaim claim = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_VERIFIED, 5L);
        claim.setVerificationBy(2L);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(claim);

        ServiceException exVerifier = assertThrows(ServiceException.class,
                () -> service.approveClaim(1L, 20L, "通过", "k"));
        assertTrue(exVerifier.getMessage().contains("审核人不能是身份核验人"));

        setOperator(5L);
        ServiceException exClaimant = assertThrows(ServiceException.class,
                () -> service.approveClaim(1L, 20L, "通过", "k"));
        assertTrue(exClaimant.getMessage().contains("审核人不能是认领人本人"));

        setOperator(3L);
        service.approveClaim(1L, 20L, "通过", "k");

        ArgumentCaptor<LostFoundClaim> patchCaptor = ArgumentCaptor.forClass(LostFoundClaim.class);
        verify(txService).reviewClaim(eq(1L), eq(20L), eq("GAD-LC-000001"),
                eq(LostFoundConstants.CLAIM_STATUS_VERIFIED), patchCaptor.capture(),
                eq(LostFoundConstants.REVIEW_PENDING), eq(LostFoundConstants.REVIEW_APPROVED), eq("通过"),
                eq(LostFoundConstants.ACTION_APPROVE), isNull(), isNull(), eq(operator), eq("k"), anyString());
        LostFoundClaim patch = patchCaptor.getValue();
        assertEquals(LostFoundConstants.CLAIM_STATUS_APPROVED, patch.getClaimStatus());
        assertEquals(LostFoundConstants.REVIEW_APPROVED, patch.getReviewResult());
        assertEquals(3L, patch.getReviewedBy());
        assertNotNull(patch.getReviewedAt());
    }

    @Test
    void rejectClaim_requiresReasonAndRevertsRecordToStored() {
        LostFoundClaim claim = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_VERIFIED, 5L);
        claim.setVerificationBy(2L);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(claim);

        setOperator(3L);
        ServiceException exReason = assertThrows(ServiceException.class,
                () -> service.rejectClaim(1L, 20L, "  ", "k"));
        assertTrue(exReason.getMessage().contains("驳回原因不能为空"));

        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING));

        service.rejectClaim(1L, 20L, "特征不符", "k");

        ArgumentCaptor<LostFoundClaim> patchCaptor = ArgumentCaptor.forClass(LostFoundClaim.class);
        ArgumentCaptor<LostFoundRecord> recordPatchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).reviewClaim(eq(1L), eq(20L), eq("GAD-LC-000001"),
                eq(LostFoundConstants.CLAIM_STATUS_VERIFIED), patchCaptor.capture(),
                eq(LostFoundConstants.REVIEW_PENDING), eq(LostFoundConstants.REVIEW_REJECTED), eq("特征不符"),
                eq(LostFoundConstants.ACTION_REJECT), eq(10L), recordPatchCaptor.capture(), eq(operator),
                eq("k"), anyString());
        assertEquals(LostFoundConstants.CLAIM_STATUS_REJECTED, patchCaptor.getValue().getClaimStatus());
        assertEquals(LostFoundConstants.REVIEW_REJECTED, patchCaptor.getValue().getReviewResult());
        assertEquals(LostFoundConstants.ITEM_STATUS_STORED, recordPatchCaptor.getValue().getItemStatus());
    }

    @Test
    void deliverClaim_requiresVerifiedIdentityAndMapsRecordStatus() {
        LostFoundClaim unverified = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_APPROVED, 5L);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(unverified);
        ServiceException exUnverified = assertThrows(ServiceException.class,
                () -> service.deliverClaim(1L, 20L, "已交付", "k"));
        assertTrue(exUnverified.getMessage().contains("认领申请尚未完成身份核验"));

        LostFoundClaim claim = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_APPROVED, 5L);
        claim.setIdentityVerified(1);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(claim);
        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING));

        service.deliverClaim(1L, 20L, "已交付", "k");

        ArgumentCaptor<LostFoundClaim> claimPatchCaptor = ArgumentCaptor.forClass(LostFoundClaim.class);
        ArgumentCaptor<LostFoundRecord> recordPatchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).deliverClaim(eq(1L), eq(20L), claimPatchCaptor.capture(), eq(10L),
                recordPatchCaptor.capture(), eq(LostFoundConstants.ACTION_DELIVER), eq("已交付"), eq(operator),
                eq("k"), anyString());
        assertEquals(LostFoundConstants.CLAIM_STATUS_DELIVERED, claimPatchCaptor.getValue().getClaimStatus());
        assertEquals(2L, claimPatchCaptor.getValue().getDeliveredBy());
        assertNotNull(claimPatchCaptor.getValue().getDeliveredAt());
        assertEquals(LostFoundConstants.ITEM_STATUS_CLAIMED, recordPatchCaptor.getValue().getItemStatus());

        LostFoundClaim lostClaim = claimEntity(21L, LostFoundConstants.CLAIM_STATUS_APPROVED, 6L);
        lostClaim.setIdentityVerified(1);
        when(txService.selectClaimInCompany(1L, 21L)).thenReturn(lostClaim);
        when(txService.selectRecordInCompany(1L, 10L)).thenReturn(recordEntity(10L,
                LostFoundConstants.ITEM_STATUS_CLAIM_PENDING, LostFoundConstants.RECORD_TYPE_LOST));

        service.deliverClaim(1L, 21L, null, "k");

        ArgumentCaptor<LostFoundRecord> returnedCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).deliverClaim(eq(1L), eq(21L), any(LostFoundClaim.class), eq(10L),
                returnedCaptor.capture(), eq(LostFoundConstants.ACTION_DELIVER), isNull(), eq(operator),
                eq("k"), anyString());
        assertEquals(LostFoundConstants.ITEM_STATUS_RETURNED, returnedCaptor.getValue().getItemStatus());
    }

    @Test
    void confirmClaim_requiresClaimantAndRejectsRepeat() {
        LostFoundClaim claim = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_DELIVERED, 5L);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(claim);

        ServiceException exSelf = assertThrows(ServiceException.class,
                () -> service.confirmClaim(1L, 20L, "k"));
        assertTrue(exSelf.getMessage().contains("仅认领人本人可确认领取"));

        setOperator(5L);
        claim.setClaimantConfirmed(1);
        ServiceException exRepeat = assertThrows(ServiceException.class,
                () -> service.confirmClaim(1L, 20L, "k"));
        assertTrue(exRepeat.getMessage().contains("认领人已确认领取，请勿重复确认"));

        claim.setClaimantConfirmed(0);
        service.confirmClaim(1L, 20L, "k");

        ArgumentCaptor<LostFoundClaim> patchCaptor = ArgumentCaptor.forClass(LostFoundClaim.class);
        verify(txService).transitionClaim(eq(1L), eq(20L), eq(LostFoundConstants.CLAIM_STATUS_DELIVERED),
                patchCaptor.capture(), eq(LostFoundConstants.ACTION_CONFIRM), isNull(), eq(operator), eq("k"),
                anyString());
        assertEquals(1, patchCaptor.getValue().getClaimantConfirmed());
        assertEquals(LostFoundConstants.CLAIM_STATUS_DELIVERED, patchCaptor.getValue().getClaimStatus());
    }

    @Test
    void cancelClaim_requiresOwnerAndRevertsRecordToStored() {
        LostFoundClaim claim = claimEntity(20L, LostFoundConstants.CLAIM_STATUS_VERIFIED, 5L);
        when(txService.selectClaimInCompany(1L, 20L)).thenReturn(claim);

        ServiceException exOwner = assertThrows(ServiceException.class,
                () -> service.cancelClaim(1L, 20L, "不领了", "k"));
        assertTrue(exOwner.getMessage().contains("仅认领人本人可取消认领申请"));

        setOperator(5L);
        when(txService.selectRecordInCompany(1L, 10L))
                .thenReturn(recordEntity(10L, LostFoundConstants.ITEM_STATUS_CLAIM_PENDING));

        service.cancelClaim(1L, 20L, "不领了", "k");

        ArgumentCaptor<LostFoundClaim> claimPatchCaptor = ArgumentCaptor.forClass(LostFoundClaim.class);
        ArgumentCaptor<LostFoundRecord> recordPatchCaptor = ArgumentCaptor.forClass(LostFoundRecord.class);
        verify(txService).cancelClaim(eq(1L), eq(20L), eq(LostFoundConstants.CLAIM_STATUS_VERIFIED),
                claimPatchCaptor.capture(), eq(10L), recordPatchCaptor.capture(), eq("不领了"), eq(operator),
                eq("k"), anyString());
        assertEquals(LostFoundConstants.CLAIM_STATUS_CANCELLED, claimPatchCaptor.getValue().getClaimStatus());
        assertEquals(LostFoundConstants.ITEM_STATUS_STORED, recordPatchCaptor.getValue().getItemStatus());
    }
}
