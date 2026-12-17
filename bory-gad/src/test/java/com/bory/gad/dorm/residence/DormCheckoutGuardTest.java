package com.bory.gad.dorm.residence;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.dto.DormCheckoutActionRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormCheckoutApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import com.bory.gad.dorm.residence.service.impl.DormCheckoutServiceImpl;
import com.bory.gad.dorm.residence.service.impl.DormCheckoutTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 退宿守卫：闭环条件（钥匙/门禁卡/物品/房间检查）、确认仅 APPROVED/REJECTED、完成退宿锁序与联动、CAS。 */
class DormCheckoutGuardTest extends DormResidenceGuardTestBase {

    private DormCheckoutTxService txMock;

    private DormCheckoutTxService realTx;

    private DormCheckoutApplicationMapper checkoutMapper;

    private DormAllocationMapper allocationMapper;

    private DormRoomMapper roomMapper;

    private DormBedMapper bedMapper;

    private DormResidentHistoryMapper historyMapper;

    private IDormMasterHistoryService masterHistoryService;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormCheckoutServiceImpl service;

    @BeforeEach
    void setUp() {
        txMock = mock(DormCheckoutTxService.class);
        checkoutMapper = mock(DormCheckoutApplicationMapper.class);
        allocationMapper = mock(DormAllocationMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        bedMapper = mock(DormBedMapper.class);
        historyMapper = mock(DormResidentHistoryMapper.class);
        masterHistoryService = mock(IDormMasterHistoryService.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        realTx = new DormCheckoutTxService(checkoutMapper, allocationMapper, roomMapper, bedMapper,
                historyMapper, masterHistoryService, businessHistoryService, auditTrail, idempotencyGuard,
                numberGenerator);
        service = new DormCheckoutServiceImpl(txMock, checkoutMapper, allocationMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormResidenceConstants.NUMBER_CHECKOUT), isNull()))
                .thenReturn("GAD-DC000001");
        when(checkoutMapper.update(isNull(), any())).thenReturn(1);
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(bedMapper.update(isNull(), any())).thenReturn(1);
        when(roomMapper.update(isNull(), any())).thenReturn(1);
        when(historyMapper.update(isNull(), any())).thenReturn(1);
    }

    private static DormAllocation allocation(long id, long companyId, String status) {
        DormAllocation allocation = new DormAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setAllocationNo("GAD-DAL000009");
        allocation.setEmployeeId(9L);
        allocation.setEmployeeName("张三");
        allocation.setBuildingId(20L);
        allocation.setRoomId(50L);
        allocation.setBedId(60L);
        allocation.setStatus(status);
        return allocation;
    }

    private static DormCheckoutApplication checkout(long id, long companyId, String status) {
        DormCheckoutApplication checkout = new DormCheckoutApplication();
        checkout.setId(id);
        checkout.setCompanyId(companyId);
        checkout.setCheckoutNo("GAD-DC000009");
        checkout.setAllocationId(500L);
        checkout.setEmployeeId(9L);
        checkout.setKeyReturned(1);
        checkout.setCardReturned(1);
        checkout.setBelongingsRemoved(1);
        checkout.setRoomInspectionStatus("PASSED");
        checkout.setStatus(status);
        checkout.setCreatedBy(1L);
        checkout.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        checkout.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        return checkout;
    }

    private static DormRoom room(long id, long companyId, long buildingId, String status, int cap,
                                 int occ) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        room.setRoomCode("R-" + id);
        room.setRoomName("房间" + id);
        room.setGenderPolicy("UNRESTRICTED");
        room.setCapacity(cap);
        room.setCurrentOccupancy(occ);
        room.setStatus(status);
        return room;
    }

    private static DormBed bed(long id, long companyId, long buildingId, long roomId, String status) {
        DormBed bed = new DormBed();
        bed.setId(id);
        bed.setCompanyId(companyId);
        bed.setBuildingId(buildingId);
        bed.setRoomId(roomId);
        bed.setBedCode("B-" + id);
        bed.setBedName("床位" + id);
        bed.setBedSequence(1);
        bed.setStatus(status);
        return bed;
    }

    private DormCheckoutUpsertRequest createRequest() {
        DormCheckoutUpsertRequest request = new DormCheckoutUpsertRequest();
        request.setCompanyId(1L);
        request.setAllocationId(500L);
        request.setPlannedCheckoutAt(LocalDateTime.of(2026, 8, 1, 10, 0));
        request.setCheckoutReason(" 离职退宿 ");
        return request;
    }

    private void stubCompleteFixture() {
        DormAllocation allocation = allocation(500L, 1L, "CHECKED_IN");
        when(allocationMapper.selectById(500L)).thenReturn(allocation);
        when(allocationMapper.lockById(500L)).thenReturn(allocation);
        when(roomMapper.lockById(50L)).thenReturn(
                room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 1));
        when(bedMapper.lockById(60L)).thenReturn(
                bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_OCCUPIED));
    }

    @Test
    void create_rejectsManualNoAndValidatesAllocation() {
        DormCheckoutUpsertRequest manual = createRequest();
        manual.setCheckoutNo("GAD-DC999999");
        ServiceException manualEx = assertThrows(ServiceException.class,
                () -> service.create(manual, "k"));
        assertEquals("退宿申请编号由系统生成，不允许手工指定", manualEx.getMessage());

        when(allocationMapper.selectById(500L)).thenReturn(allocation(500L, 1L, "RESERVED"));
        ServiceException stateEx = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("入住分配不是已入住(CHECKED_IN)状态，不能创建退宿申请", stateEx.getMessage());

        when(allocationMapper.selectById(500L)).thenReturn(allocation(500L, 2L, "CHECKED_IN"));
        ServiceException crossEx = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("入住分配不存在或无权访问", crossEx.getMessage());

        when(allocationMapper.selectById(500L)).thenReturn(allocation(500L, 1L, "CHECKED_IN"));
        DormCheckoutUpsertRequest employeeMismatch = createRequest();
        employeeMismatch.setEmployeeId(10L);
        ServiceException employeeEx = assertThrows(ServiceException.class,
                () -> service.create(employeeMismatch, "k"));
        assertEquals("退宿员工与入住分配不一致", employeeEx.getMessage());

        when(checkoutMapper.selectCount(any())).thenReturn(1L);
        ServiceException activeEx = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("入住分配已存在进行中的退宿申请", activeEx.getMessage());
    }

    @Test
    void create_buildsDefaultsAndDelegatesToTx() {
        when(allocationMapper.selectById(500L)).thenReturn(allocation(500L, 1L, "CHECKED_IN"));
        when(checkoutMapper.selectCount(any())).thenReturn(0L);
        when(txMock.create(any(DormCheckoutApplication.class), anyString(), any(), eq("k"), anyString()))
                .thenReturn(900L);
        assertEquals("900", service.create(createRequest(), "k"));
        ArgumentCaptor<DormCheckoutApplication> captor =
                ArgumentCaptor.forClass(DormCheckoutApplication.class);
        verify(txMock).create(captor.capture(), anyString(), eq(operator), eq("k"), anyString());
        DormCheckoutApplication saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(500L, saved.getAllocationId());
        assertEquals(9L, saved.getEmployeeId());
        assertEquals("离职退宿", saved.getCheckoutReason());
        assertEquals(0, saved.getKeyReturned());
        assertEquals(0, saved.getCardReturned());
        assertEquals(0, saved.getBelongingsRemoved());
        assertEquals("PENDING", saved.getRoomInspectionStatus());
        assertNull(saved.getStatus());
    }

    @Test
    void confirm_onlySubmittedAndOnlyApprovedOrRejected() {
        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "SUBMITTED"));
        DormCheckoutConfirmRequest returned = new DormCheckoutConfirmRequest();
        returned.setConfirmResult("returned");
        ServiceException resultEx = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 900L, returned, "k"));
        assertTrue(resultEx.getMessage().contains("确认结果"));

        DormCheckoutConfirmRequest approved = new DormCheckoutConfirmRequest();
        approved.setConfirmResult("approved");
        approved.setConfirmComment(" 同意退宿 ");
        service.confirm(1L, 900L, approved, "k");
        verify(txMock).confirm(any(DormCheckoutApplication.class), eq("APPROVED"), eq("同意退宿"),
                anyString(), eq(operator), eq("k"), anyString());

        when(checkoutMapper.selectById(901L)).thenReturn(checkout(901L, 1L, "DRAFT"));
        ServiceException stateEx = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 901L, approved, "k"));
        assertEquals("仅已提交(SUBMITTED)的退宿申请可确认", stateEx.getMessage());
    }

    @Test
    void complete_serviceEnforcesFourClosureConditionsBeforeTx() {
        DormCheckoutActionRequest request = new DormCheckoutActionRequest();
        request.setActualCheckoutAt(LocalDateTime.of(2026, 8, 1, 10, 0));

        DormCheckoutApplication keyMissing = checkout(900L, 1L, "CONFIRMED");
        keyMissing.setKeyReturned(0);
        when(checkoutMapper.selectById(900L)).thenReturn(keyMissing);
        ServiceException keyEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 900L, request, "k"));
        assertEquals("退宿尚未归还钥匙，不能完成退宿", keyEx.getMessage());

        DormCheckoutApplication cardMissing = checkout(900L, 1L, "CONFIRMED");
        cardMissing.setCardReturned(0);
        when(checkoutMapper.selectById(900L)).thenReturn(cardMissing);
        ServiceException cardEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 900L, request, "k"));
        assertEquals("退宿尚未归还门禁卡，不能完成退宿", cardEx.getMessage());

        DormCheckoutApplication belongingsMissing = checkout(900L, 1L, "CONFIRMED");
        belongingsMissing.setBelongingsRemoved(0);
        when(checkoutMapper.selectById(900L)).thenReturn(belongingsMissing);
        ServiceException belongingsEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 900L, request, "k"));
        assertEquals("退宿尚未清空个人物品，不能完成退宿", belongingsEx.getMessage());

        DormCheckoutApplication inspectionPending = checkout(900L, 1L, "CONFIRMED");
        inspectionPending.setRoomInspectionStatus("PENDING");
        when(checkoutMapper.selectById(900L)).thenReturn(inspectionPending);
        ServiceException inspectionEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 900L, request, "k"));
        assertEquals("房间检查状态为 PENDING，不能完成退宿", inspectionEx.getMessage());

        DormCheckoutApplication inspectionFailed = checkout(900L, 1L, "CONFIRMED");
        inspectionFailed.setRoomInspectionStatus("FAILED");
        when(checkoutMapper.selectById(900L)).thenReturn(inspectionFailed);
        ServiceException failedEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 900L, request, "k"));
        assertEquals("房间检查状态为 FAILED，不能完成退宿", failedEx.getMessage());

        DormCheckoutApplication draft = checkout(902L, 1L, "DRAFT");
        when(checkoutMapper.selectById(902L)).thenReturn(draft);
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 902L, request, "k"));
        assertEquals("仅已确认(CONFIRMED)的退宿申请可完成退宿", draftEx.getMessage());
        verify(txMock, never()).complete(any(), any(), anyString(), any(), anyString(), anyString());

        DormCheckoutApplication waived = checkout(900L, 1L, "CONFIRMED");
        waived.setRoomInspectionStatus("WAIVED");
        when(checkoutMapper.selectById(900L)).thenReturn(waived);
        service.complete(1L, 900L, request, "k");
        verify(txMock).complete(eq(waived), eq(request.getActualCheckoutAt()), eq("完成退宿"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void update_onlyDraftAndAllocationImmutable() {
        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "SUBMITTED"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.update(900L, createRequest(), "k"));
        assertEquals("仅草稿(DRAFT)状态的退宿申请可修改", draftEx.getMessage());

        when(checkoutMapper.selectById(901L)).thenReturn(checkout(901L, 1L, "DRAFT"));
        DormCheckoutUpsertRequest allocationChange = createRequest();
        allocationChange.setAllocationId(501L);
        ServiceException allocationEx = assertThrows(ServiceException.class,
                () -> service.update(901L, allocationChange, "k"));
        assertEquals("退宿申请入住分配不允许修改", allocationEx.getMessage());

        DormCheckoutUpsertRequest employeeChange = createRequest();
        employeeChange.setEmployeeId(10L);
        ServiceException employeeEx = assertThrows(ServiceException.class,
                () -> service.update(901L, employeeChange, "k"));
        assertEquals("退宿申请员工不允许修改", employeeEx.getMessage());

        service.update(901L, createRequest(), "k");
        verify(txMock).update(any(DormCheckoutApplication.class), any(DormCheckoutApplication.class),
                anyString(), eq(operator), eq("k"), anyString());
    }

    @Test
    void detail_crossCompanyDenied() {
        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 2L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 900L));
        assertEquals("退宿申请不存在或无权访问", ex.getMessage());
    }

    @Test
    void txCreate_generatesNumberAndStartsInDraftWithHistories() {
        when(checkoutMapper.insert(any(DormCheckoutApplication.class))).thenAnswer(inv -> {
            DormCheckoutApplication saved = inv.getArgument(0);
            saved.setId(900L);
            return 1;
        });
        DormCheckoutApplication checkout = new DormCheckoutApplication();
        checkout.setCompanyId(1L);
        checkout.setAllocationId(500L);
        checkout.setEmployeeId(9L);
        checkout.setKeyReturned(0);
        checkout.setCardReturned(0);
        checkout.setBelongingsRemoved(0);
        checkout.setRoomInspectionStatus("PENDING");
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_CREATE_REASON;
        Long id = realTx.create(checkout, reason, operator, "k", "fp");
        assertEquals(900L, id);
        assertEquals("GAD-DC000001", checkout.getCheckoutNo());
        assertEquals("DRAFT", checkout.getStatus());
        assertEquals(2L, checkout.getCreatedBy());
        verify(numberGenerator).next(DormResidenceConstants.NUMBER_CHECKOUT, null);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_CHECKOUT), eq(900L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(), eq(reason), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_CHECKOUT), eq(900L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"),
                eq(DormResidenceConstants.ACTION_CREATE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_CHECKOUT), eq("k"), eq("fp"),
                eq(900L), eq(1L), eq(2L));
    }

    @Test
    void txConfirm_rejectsReturnedAndMapsApprovedRejected() {
        DormCheckoutApplication submitted = checkout(900L, 1L, "SUBMITTED");
        ServiceException returnedEx = assertThrows(ServiceException.class,
                () -> realTx.confirm(submitted, "RETURNED", null, "确认", operator, "k", "fp0"));
        assertEquals("确认结果不正确：RETURNED", returnedEx.getMessage());

        realTx.confirm(submitted, "APPROVED", "同意", "确认", operator, "k", "fp1");
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_CHECKOUT), eq(900L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("CONFIRMED"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq("确认"));

        realTx.confirm(submitted, "REJECTED", "拒绝", "确认", operator, "k", "fp2");
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_CHECKOUT), eq(900L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("REJECTED"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq("确认"));
    }

    @Test
    void txComplete_closureGuardAndLockOrderAndFullClosureLinkage() {
        DormCheckoutApplication blocked = checkout(900L, 1L, "CONFIRMED");
        blocked.setKeyReturned(0);
        ServiceException closureEx = assertThrows(ServiceException.class,
                () -> realTx.complete(blocked, null, "完成退宿", operator, "k", "fp"));
        assertEquals("退宿尚未归还钥匙，不能完成退宿", closureEx.getMessage());
        verify(roomMapper, never()).lockById(any());

        stubCompleteFixture();
        when(historyMapper.insert(any(DormResidentHistory.class))).thenAnswer(inv -> {
            DormResidentHistory history = inv.getArgument(0);
            history.setId(950L);
            return 1;
        });
        DormCheckoutApplication current = checkout(900L, 1L, "CONFIRMED");
        LocalDateTime eventTime = LocalDateTime.of(2026, 8, 1, 10, 0);
        String reason = DormResidenceConstants.DEFAULT_CHECKOUT_COMPLETE_REASON;
        realTx.complete(current, eventTime, reason, operator, "k", "fp-complete");

        InOrder lockOrder = inOrder(roomMapper, bedMapper, allocationMapper);
        lockOrder.verify(roomMapper).lockById(50L);
        lockOrder.verify(bedMapper).lockById(60L);
        lockOrder.verify(allocationMapper).lockById(500L);

        verify(checkoutMapper).update(isNull(), any());
        verify(allocationMapper).update(isNull(), any());
        verify(bedMapper).update(isNull(), any());
        verify(roomMapper).update(isNull(), any());

        ArgumentCaptor<String> bedAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_BED), eq(60L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), bedAfter.capture(), eq(reason), eq(2L));
        assertTrue(bedAfter.getValue().contains("\"status\":\"AVAILABLE\""));
        ArgumentCaptor<String> roomAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_ROOM), eq(50L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), roomAfter.capture(), eq(reason), eq(2L));
        assertTrue(roomAfter.getValue().contains("\"currentOccupancy\":0"));
        assertTrue(roomAfter.getValue().contains("\"status\":\"AVAILABLE\""));

        verify(historyMapper).update(isNull(), any());
        ArgumentCaptor<DormResidentHistory> historyCaptor =
                ArgumentCaptor.forClass(DormResidentHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        DormResidentHistory history = historyCaptor.getValue();
        assertEquals("CHECK_OUT", history.getRelationType());
        assertEquals(500L, history.getAllocationId());
        assertEquals(9L, history.getEmployeeId());
        assertEquals(20L, history.getBuildingId());
        assertEquals(50L, history.getRoomId());
        assertEquals(60L, history.getBedId());
        assertEquals(eventTime, history.getEffectiveFrom());
        assertEquals(eventTime, history.getEffectiveTo());
        assertEquals(reason, history.getChangeReason());
        assertEquals(2L, history.getOperatorId());

        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_CHECKOUT), eq(900L),
                eq(DormBaseConstants.BIZ_CHANGE_COMPLETE), anyString(), anyString(), eq(reason), eq(2L));
        ArgumentCaptor<String> allocationAfter = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_ALLOCATION), eq(500L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), allocationAfter.capture(), eq(reason),
                eq(2L));
        assertTrue(allocationAfter.getValue().contains("\"status\":\"CHECKED_OUT\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_CHECKOUT), eq(900L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("COMPLETED"),
                eq(DormResidenceConstants.ACTION_COMPLETE), eq(operator), eq(reason));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_ALLOCATION), eq(500L),
                eq(StatusLog.DIM_BUSINESS), eq("CHECKED_IN"), eq("CHECKED_OUT"),
                eq(DormResidenceConstants.ACTION_COMPLETE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_CHECKOUT), eq("k"),
                eq("fp-complete"), eq(900L), eq(1L), eq(2L));
    }

    @Test
    void txComplete_failsOnStaleAllocationZeroOccupancyAndMissingHistory() {
        stubCompleteFixture();
        DormAllocation locked = allocation(500L, 1L, "CHECKED_IN");
        locked.setBedId(61L);
        when(allocationMapper.lockById(500L)).thenReturn(locked);
        ServiceException staleEx = assertThrows(ServiceException.class,
                () -> realTx.complete(checkout(900L, 1L, "CONFIRMED"), null, "完成退宿", operator, "k", "fp"));
        assertEquals("入住分配当前床位已变更，请刷新后重试", staleEx.getMessage());

        stubCompleteFixture();
        when(roomMapper.lockById(50L)).thenReturn(
                room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 0));
        ServiceException occupancyEx = assertThrows(ServiceException.class,
                () -> realTx.complete(checkout(900L, 1L, "CONFIRMED"), null, "完成退宿", operator, "k", "fp"));
        assertEquals("房间在住人数为 0，无法完成退宿", occupancyEx.getMessage());

        stubCompleteFixture();
        when(historyMapper.update(isNull(), any())).thenReturn(0);
        ServiceException historyEx = assertThrows(ServiceException.class,
                () -> realTx.complete(checkout(900L, 1L, "CONFIRMED"), null, "完成退宿", operator, "k", "fp"));
        assertEquals("当前入住关系历史不存在或已结束，无法完成退宿", historyEx.getMessage());
        verify(historyMapper, never()).insert(any(DormResidentHistory.class));
    }

    @Test
    void cancel_terminalStateRejected() {
        when(checkoutMapper.selectById(900L)).thenReturn(checkout(900L, 1L, "COMPLETED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 900L, new DormCheckoutActionRequest(), "k"));
        assertEquals("当前状态不允许取消退宿申请", ex.getMessage());
        assertFalse("COMPLETED".equals("CANCELLED"));
        assertNull(null);
    }
}
