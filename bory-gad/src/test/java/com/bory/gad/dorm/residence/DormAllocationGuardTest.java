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
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.dto.DormAllocationActionRequest;
import com.bory.gad.dorm.residence.dto.DormAllocationUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationReviewMapper;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import com.bory.gad.dorm.residence.service.impl.DormAllocationServiceImpl;
import com.bory.gad.dorm.residence.service.impl.DormAllocationTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 入住分配守卫：锁序房间→床位、状态/容量/有效分配复核、房间人数与状态同步、关系历史只追加、CAS 冲突。 */
class DormAllocationGuardTest extends DormResidenceGuardTestBase {

    private DormAllocationTxService txMock;

    private DormAllocationTxService realTx;

    private DormAllocationMapper allocationMapper;

    private DormApplicationMapper applicationMapper;

    private DormApplicationReviewMapper reviewMapper;

    private DormRoomMapper roomMapper;

    private DormBedMapper bedMapper;

    private DormResidentHistoryMapper historyMapper;

    private IDormMasterHistoryService masterHistoryService;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormAllocationServiceImpl service;

    @BeforeEach
    void setUp() {
        txMock = mock(DormAllocationTxService.class);
        allocationMapper = mock(DormAllocationMapper.class);
        applicationMapper = mock(DormApplicationMapper.class);
        reviewMapper = mock(DormApplicationReviewMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        bedMapper = mock(DormBedMapper.class);
        historyMapper = mock(DormResidentHistoryMapper.class);
        masterHistoryService = mock(IDormMasterHistoryService.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        realTx = new DormAllocationTxService(allocationMapper, applicationMapper, reviewMapper, roomMapper,
                bedMapper, historyMapper, masterHistoryService, businessHistoryService, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new DormAllocationServiceImpl(txMock, allocationMapper, roomMapper, bedMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormResidenceConstants.NUMBER_ALLOCATION), isNull()))
                .thenReturn("GAD-DAL000001");
    }

    private DormAllocationUpsertRequest request() {
        DormAllocationUpsertRequest request = new DormAllocationUpsertRequest();
        request.setCompanyId(1L);
        request.setEmployeeId(9L);
        request.setEmployeeName(" 张三 ");
        request.setDepartmentId(3L);
        request.setBuildingId(20L);
        request.setRoomId(50L);
        request.setBedId(60L);
        request.setPlannedCheckinDate(java.time.LocalDate.of(2026, 5, 1));
        request.setPlannedCheckoutDate(java.time.LocalDate.of(2026, 12, 31));
        request.setRemark(" 备注 ");
        return request;
    }

    private static DormRoom room(long id, long companyId, long buildingId, String status, int cap,
                                 int occ) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        room.setRoomCode("R-" + id);
        room.setRoomName("房间" + id);
        room.setGenderPolicy(DormBaseConstants.GENDER_UNRESTRICTED);
        room.setCapacity(cap);
        room.setCurrentOccupancy(occ);
        room.setMonthlyRent(new BigDecimal("300.00"));
        room.setMonthlyServiceFee(new BigDecimal("30.00"));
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
        bed.setMonthlyRent(new BigDecimal("100.00"));
        bed.setMonthlyServiceFee(null);
        bed.setStatus(status);
        return bed;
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
        allocation.setAllocationType("NORMAL");
        allocation.setAllocatedBy(1L);
        allocation.setAllocatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        allocation.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        allocation.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        return allocation;
    }

    @Test
    void stateTransitionMatrixProtectsTerminalStates() {
        assertTrue(DormResidenceConstants.canTransitAllocation("RESERVED", "CHECKED_IN"));
        assertTrue(DormResidenceConstants.canTransitAllocation("RESERVED", "CANCELLED"));
        assertTrue(DormResidenceConstants.canTransitAllocation("CHECKED_IN", "CHECKED_OUT"));
        assertTrue(DormResidenceConstants.canTransitAllocation("CHECKED_IN", "TERMINATED"));
        assertFalse(DormResidenceConstants.canTransitAllocation("RESERVED", "CHECKED_OUT"));
        assertFalse(DormResidenceConstants.canTransitAllocation("CHECKED_IN", "RESERVED"));
        assertFalse(DormResidenceConstants.canTransitAllocation("TERMINATED", "CHECKED_IN"));
        assertFalse(DormResidenceConstants.canTransitAllocation("CANCELLED", "RESERVED"));
        assertFalse(DormResidenceConstants.canTransitAllocation("CHECKED_OUT", "CANCELLED"));
    }

    @Test
    void create_rejectsManualNoAndValidatesOwnershipAndFees() {
        DormAllocationUpsertRequest manual = request();
        manual.setAllocationNo("GAD-DAL999999");
        ServiceException manualEx = assertThrows(ServiceException.class,
                () -> service.create(manual, "k"));
        assertEquals("入住分配编号由系统生成，不允许手工指定", manualEx.getMessage());

        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 1);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(roomMapper.selectById(50L)).thenReturn(room);
        when(bedMapper.selectById(60L)).thenReturn(bed);

        DormAllocationUpsertRequest noCurrency = request();
        ServiceException currencyEx = assertThrows(ServiceException.class,
                () -> service.create(noCurrency, "k"));
        assertEquals("币种不能为空", currencyEx.getMessage());

        DormAllocationUpsertRequest valid = request();
        valid.setCurrencyCode("cny");
        valid.setAllocationType("temporary");
        when(txMock.create(any(DormAllocation.class), anyString(), any(), eq("k"), anyString()))
                .thenReturn(500L);
        assertEquals("500", service.create(valid, "k"));
        ArgumentCaptor<DormAllocation> captor = ArgumentCaptor.forClass(DormAllocation.class);
        verify(txMock).create(captor.capture(), anyString(), eq(operator), eq("k"), anyString());
        DormAllocation saved = captor.getValue();
        assertEquals("张三", saved.getEmployeeName());
        assertEquals("TEMPORARY", saved.getAllocationType());
        assertEquals(new BigDecimal("100.00"), saved.getRentAmount());
        assertEquals(new BigDecimal("30.00"), saved.getServiceFeeAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("备注", saved.getRemark());
    }

    @Test
    void create_rejectsMismatchedBedRoomAndCrossCompanyResources() {
        when(roomMapper.selectById(50L)).thenReturn(
                room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 0));
        DormBed otherRoom = bed(60L, 1L, 20L, 51L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(bedMapper.selectById(60L)).thenReturn(otherRoom);
        DormAllocationUpsertRequest request = request();
        request.setCurrencyCode("CNY");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertEquals("床位与房间/楼栋归属不一致", ex.getMessage());

        when(roomMapper.selectById(50L)).thenReturn(null);
        ServiceException roomEx = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertEquals("房间不存在或无权访问", roomEx.getMessage());
    }

    @Test
    void cancelCheckinTerminate_serviceGuards() {
        when(allocationMapper.selectById(500L)).thenReturn(allocation(500L, 1L, "RESERVED"));
        DormAllocationActionRequest request = new DormAllocationActionRequest();
        service.cancel(1L, 500L, request, "k");
        verify(txMock).cancel(any(DormAllocation.class), eq("取消入住分配"), eq(operator), eq("k"),
                anyString());
        service.checkin(1L, 500L, request, "k");
        verify(txMock).checkin(any(DormAllocation.class), isNull(), eq("办理入住"), eq(operator), eq("k"),
                anyString());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.terminate(1L, 500L, request, "k"));
        assertEquals("仅已入住(CHECKED_IN)的入住分配可终止", ex.getMessage());

        when(allocationMapper.selectById(501L)).thenReturn(allocation(501L, 2L, "RESERVED"));
        ServiceException cross = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 501L, request, "k"));
        assertEquals("入住分配不存在或无权访问", cross.getMessage());
    }

    @Test
    void detail_crossCompanyDenied() {
        when(allocationMapper.selectById(500L)).thenReturn(allocation(500L, 2L, "RESERVED"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 500L));
        assertEquals("入住分配不存在或无权访问", ex.getMessage());
    }

    @Test
    void txCreate_locksRoomThenBedAndReservesBedWithMasterAndBusinessHistory() {
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 1);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        when(allocationMapper.selectCount(any())).thenReturn(0L);
        when(allocationMapper.insert(any(DormAllocation.class))).thenAnswer(inv -> {
            DormAllocation saved = inv.getArgument(0);
            saved.setId(500L);
            return 1;
        });
        when(bedMapper.update(isNull(), any())).thenReturn(1);

        DormAllocation allocation = new DormAllocation();
        allocation.setCompanyId(1L);
        allocation.setEmployeeId(9L);
        allocation.setEmployeeName("张三");
        allocation.setBuildingId(20L);
        allocation.setRoomId(50L);
        allocation.setBedId(60L);
        String reason = DormResidenceConstants.DEFAULT_ALLOCATION_CREATE_REASON;
        Long id = realTx.create(allocation, reason, operator, "k", "fp-alloc");
        assertEquals(500L, id);

        InOrder lockOrder = inOrder(roomMapper, bedMapper);
        lockOrder.verify(roomMapper).lockById(50L);
        lockOrder.verify(bedMapper).lockById(60L);

        assertEquals("GAD-DAL000001", allocation.getAllocationNo());
        assertEquals("RESERVED", allocation.getStatus());
        assertEquals(2L, allocation.getAllocatedBy());
        verify(allocationMapper).insert(allocation);
        verify(bedMapper).update(isNull(), any());
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_BED), eq(60L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), anyString(), eq(reason), eq(2L));
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_ALLOCATION), eq(500L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(), eq(reason), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_ALLOCATION), eq(500L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("RESERVED"),
                eq(DormResidenceConstants.ACTION_CREATE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_ALLOCATION), eq("k"), eq("fp-alloc"),
                eq(500L), eq(1L), eq(2L));
        assertTrue(Integer.valueOf(1).equals(room.getCurrentOccupancy()));
    }

    @Test
    void txCreate_rejectsRoomStateCapacityBedStateAndActiveConflict() {
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 1);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        DormAllocation allocation = new DormAllocation();
        allocation.setCompanyId(1L);
        allocation.setEmployeeId(9L);
        allocation.setBuildingId(20L);
        allocation.setRoomId(50L);
        allocation.setBedId(60L);

        room.setStatus(DormBaseConstants.ROOM_STATUS_MAINTENANCE);
        ServiceException maint = assertThrows(ServiceException.class,
                () -> realTx.create(allocation, "r", operator, "k", "fp"));
        assertEquals("房间当前状态不允许分配入住：MAINTENANCE", maint.getMessage());

        room.setStatus(DormBaseConstants.ROOM_STATUS_AVAILABLE);
        room.setCurrentOccupancy(2);
        ServiceException full = assertThrows(ServiceException.class,
                () -> realTx.create(allocation, "r", operator, "k", "fp"));
        assertEquals("房间已满，无法分配入住", full.getMessage());

        room.setCurrentOccupancy(1);
        bed.setStatus(DormBaseConstants.BED_STATUS_OCCUPIED);
        ServiceException bedState = assertThrows(ServiceException.class,
                () -> realTx.create(allocation, "r", operator, "k", "fp"));
        assertEquals("床位当前状态不允许分配入住：OCCUPIED", bedState.getMessage());

        bed.setStatus(DormBaseConstants.BED_STATUS_AVAILABLE);
        when(allocationMapper.selectCount(any())).thenReturn(1L);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> realTx.create(allocation, "r", operator, "k", "fp"));
        assertEquals("床位已存在有效入住分配", conflict.getMessage());
        verify(allocationMapper, never()).insert(any(DormAllocation.class));
    }

    @Test
    void txCreate_crossCompanyRoomRejected() {
        when(roomMapper.lockById(50L)).thenReturn(
                room(50L, 2L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 0));
        DormAllocation allocation = new DormAllocation();
        allocation.setCompanyId(1L);
        allocation.setBuildingId(20L);
        allocation.setRoomId(50L);
        allocation.setBedId(60L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.create(allocation, "r", operator, "k", "fp"));
        assertEquals("房间不存在或无权访问", ex.getMessage());
        verify(bedMapper, never()).lockById(any());
    }

    @Test
    void txCreate_withConfirmedApplicationMovesToAllocatedAndAppendsReview() {
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 0);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        when(allocationMapper.selectCount(any())).thenReturn(0L);
        when(allocationMapper.insert(any(DormAllocation.class))).thenAnswer(inv -> {
            DormAllocation saved = inv.getArgument(0);
            saved.setId(500L);
            return 1;
        });
        when(bedMapper.update(isNull(), any())).thenReturn(1);
        DormApplication application = new DormApplication();
        application.setId(300L);
        application.setCompanyId(1L);
        application.setEmployeeId(9L);
        application.setStatus("CONFIRMED");
        when(applicationMapper.selectById(300L)).thenReturn(application);
        when(applicationMapper.update(isNull(), any())).thenReturn(1);
        when(reviewMapper.insert(any(DormApplicationReview.class))).thenAnswer(inv -> {
            DormApplicationReview review = inv.getArgument(0);
            review.setId(601L);
            return 1;
        });

        DormAllocation allocation = new DormAllocation();
        allocation.setCompanyId(1L);
        allocation.setApplicationId(300L);
        allocation.setEmployeeId(9L);
        allocation.setBuildingId(20L);
        allocation.setRoomId(50L);
        allocation.setBedId(60L);
        realTx.create(allocation, "分配", operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        ArgumentCaptor<DormApplicationReview> reviewCaptor =
                ArgumentCaptor.forClass(DormApplicationReview.class);
        verify(reviewMapper).insert(reviewCaptor.capture());
        DormApplicationReview review = reviewCaptor.getValue();
        assertEquals(300L, review.getApplicationId());
        assertEquals("APPROVED", review.getReviewResult());
        assertEquals(2L, review.getReviewerId());
        assertEquals("入住分配确认：GAD-DAL000001", review.getReviewComment());
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_APPLICATION), eq(300L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), anyString(), eq("分配"), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_APPLICATION), eq(300L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("ALLOCATED"),
                eq(DormResidenceConstants.ACTION_ALLOCATE), eq(operator), eq("分配"));
    }

    @Test
    void txCreate_applicationNotConfirmedRejected() {
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 0);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_AVAILABLE);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        when(allocationMapper.selectCount(any())).thenReturn(0L);
        DormApplication application = new DormApplication();
        application.setId(300L);
        application.setCompanyId(1L);
        application.setEmployeeId(9L);
        application.setStatus("SUBMITTED");
        when(applicationMapper.selectById(300L)).thenReturn(application);
        DormAllocation allocation = new DormAllocation();
        allocation.setCompanyId(1L);
        allocation.setApplicationId(300L);
        allocation.setEmployeeId(9L);
        allocation.setBuildingId(20L);
        allocation.setRoomId(50L);
        allocation.setBedId(60L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.create(allocation, "r", operator, "k", "fp"));
        assertEquals("住宿申请未处于已确认(CONFIRMED)状态，不能分配入住", ex.getMessage());
    }

    @Test
    void txCancel_releasesReservedBedAndWritesHistories() {
        DormAllocation current = allocation(500L, 1L, "RESERVED");
        DormBed reserved = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_RESERVED);
        when(bedMapper.lockById(60L)).thenReturn(reserved);
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(bedMapper.update(isNull(), any())).thenReturn(1);
        realTx.cancel(current, "取消预占", operator, "k", "fp");

        ArgumentCaptor<String> bedAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_BED), eq(60L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), bedAfter.capture(), eq("取消预占"), eq(2L));
        assertTrue(bedAfter.getValue().contains("\"status\":\"AVAILABLE\""));
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_ALLOCATION), eq(500L),
                eq(DormBaseConstants.BIZ_CHANGE_CANCEL), anyString(), anyString(), eq("取消预占"), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_ALLOCATION), eq(500L),
                eq(StatusLog.DIM_BUSINESS), eq("RESERVED"), eq("CANCELLED"),
                eq(DormResidenceConstants.ACTION_CANCEL), eq(operator), eq("取消预占"));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_ALLOCATION), eq("k"), eq("fp"),
                eq(500L), eq(1L), eq(2L));

        reserved.setStatus(DormBaseConstants.BED_STATUS_AVAILABLE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.cancel(current, "取消", operator, "k", "fp2"));
        assertEquals("床位当前状态不是预占(RESERVED)，无法取消入住分配", ex.getMessage());
    }

    @Test
    void txCheckin_movesAllocationBedAndRoomAndAppendsActiveHistory() {
        DormAllocation current = allocation(500L, 1L, "RESERVED");
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 1);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_RESERVED);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(bedMapper.update(isNull(), any())).thenReturn(1);
        when(roomMapper.update(isNull(), any())).thenReturn(1);
        when(historyMapper.insert(any(DormResidentHistory.class))).thenAnswer(inv -> {
            DormResidentHistory history = inv.getArgument(0);
            history.setId(700L);
            return 1;
        });
        LocalDateTime eventTime = LocalDateTime.of(2026, 5, 1, 8, 0);
        realTx.checkin(current, eventTime, "办理入住", operator, "k", "fp-checkin");

        InOrder lockOrder = inOrder(roomMapper, bedMapper);
        lockOrder.verify(roomMapper).lockById(50L);
        lockOrder.verify(bedMapper).lockById(60L);
        verify(roomMapper).update(isNull(), any());
        ArgumentCaptor<String> roomAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_ROOM), eq(50L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), roomAfter.capture(), eq("办理入住"), eq(2L));
        assertTrue(roomAfter.getValue().contains("\"currentOccupancy\":2"));
        assertTrue(roomAfter.getValue().contains("\"status\":\"FULL\""));
        ArgumentCaptor<DormResidentHistory> historyCaptor =
                ArgumentCaptor.forClass(DormResidentHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        DormResidentHistory history = historyCaptor.getValue();
        assertEquals("CHECK_IN", history.getRelationType());
        assertEquals(500L, history.getAllocationId());
        assertEquals(9L, history.getEmployeeId());
        assertEquals(20L, history.getBuildingId());
        assertEquals(50L, history.getRoomId());
        assertEquals(60L, history.getBedId());
        assertEquals(eventTime, history.getEffectiveFrom());
        assertNull(history.getEffectiveTo());
        assertEquals("办理入住", history.getChangeReason());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_ALLOCATION), eq(500L),
                eq(StatusLog.DIM_BUSINESS), eq("RESERVED"), eq("CHECKED_IN"),
                eq(DormResidenceConstants.ACTION_CHECKIN), eq(operator), eq("办理入住"));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_ALLOCATION), eq("k"), eq("fp-checkin"),
                eq(500L), eq(1L), eq(2L));
    }

    @Test
    void txCheckin_rejectsBlockedRoomAndFullRoom() {
        DormAllocation current = allocation(500L, 1L, "RESERVED");
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_MAINTENANCE, 2, 0);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_RESERVED);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        ServiceException blocked = assertThrows(ServiceException.class,
                () -> realTx.checkin(current, null, "入住", operator, "k", "fp"));
        assertEquals("房间当前状态不允许办理入住：MAINTENANCE", blocked.getMessage());

        room.setStatus(DormBaseConstants.ROOM_STATUS_AVAILABLE);
        room.setCurrentOccupancy(2);
        ServiceException full = assertThrows(ServiceException.class,
                () -> realTx.checkin(current, null, "入住", operator, "k", "fp"));
        assertEquals("房间已满，无法办理入住", full.getMessage());
        verify(historyMapper, never()).insert(any(DormResidentHistory.class));
    }

    @Test
    void txTerminate_endsHistoryAndInsertsClosedCheckoutRecordPreservingBlockedRoomStatus() {
        DormAllocation current = allocation(500L, 1L, "CHECKED_IN");
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_MAINTENANCE, 2, 1);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_OCCUPIED);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(bedMapper.update(isNull(), any())).thenReturn(1);
        when(roomMapper.update(isNull(), any())).thenReturn(1);
        when(historyMapper.update(isNull(), any())).thenReturn(1);
        when(historyMapper.insert(any(DormResidentHistory.class))).thenAnswer(inv -> {
            DormResidentHistory history = inv.getArgument(0);
            history.setId(701L);
            return 1;
        });
        LocalDateTime eventTime = LocalDateTime.of(2026, 6, 1, 18, 0);
        realTx.terminate(current, eventTime, "终止入住", operator, "k", "fp-term");

        verify(historyMapper).update(isNull(), any());
        ArgumentCaptor<String> roomAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_ROOM), eq(50L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), roomAfter.capture(), eq("终止入住"), eq(2L));
        assertTrue(roomAfter.getValue().contains("\"currentOccupancy\":0"));
        assertTrue(roomAfter.getValue().contains("\"status\":\"MAINTENANCE\""));
        ArgumentCaptor<DormResidentHistory> historyCaptor =
                ArgumentCaptor.forClass(DormResidentHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        DormResidentHistory history = historyCaptor.getValue();
        assertEquals("CHECK_OUT", history.getRelationType());
        assertEquals(eventTime, history.getEffectiveFrom());
        assertEquals(eventTime, history.getEffectiveTo());
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_ALLOCATION), eq(500L),
                eq(StatusLog.DIM_BUSINESS), eq("CHECKED_IN"), eq("TERMINATED"),
                eq(DormResidenceConstants.ACTION_TERMINATE), eq(operator), eq("终止入住"));
    }

    @Test
    void txTerminate_failsWhenNoActiveHistoryEnded() {
        DormAllocation current = allocation(500L, 1L, "CHECKED_IN");
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 1);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_OCCUPIED);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(bedMapper.update(isNull(), any())).thenReturn(1);
        when(roomMapper.update(isNull(), any())).thenReturn(1);
        when(historyMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.terminate(current, null, "终止", operator, "k", "fp"));
        assertEquals("当前入住关系历史不存在或已结束，无法终止入住", ex.getMessage());
        verify(historyMapper, never()).insert(any(DormResidentHistory.class));
    }

    @Test
    void txCheckin_casZeroAllocationRowsThrows() {
        DormAllocation current = allocation(500L, 1L, "RESERVED");
        DormRoom room = room(50L, 1L, 20L, DormBaseConstants.ROOM_STATUS_AVAILABLE, 2, 0);
        DormBed bed = bed(60L, 1L, 20L, 50L, DormBaseConstants.BED_STATUS_RESERVED);
        when(roomMapper.lockById(50L)).thenReturn(room);
        when(bedMapper.lockById(60L)).thenReturn(bed);
        when(allocationMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.checkin(current, null, "入住", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("入住分配"));
        verify(bedMapper, never()).update(isNull(), any());
        verify(historyMapper, never()).insert(any(DormResidentHistory.class));
    }

    @Test
    void txTerminate_rejectsNonCheckedInStatus() {
        DormAllocation current = allocation(500L, 1L, "RESERVED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.terminate(current, null, "终止", operator, "k", "fp"));
        assertEquals("仅已入住(CHECKED_IN)的入住分配可终止", ex.getMessage());
        verify(roomMapper, never()).lockById(any());
    }

    @Test
    void page_returnsEmptyPageWhenMapperReturnsNull() {
        var query = new com.bory.gad.dorm.residence.dto.DormAllocationQuery();
        query.setCompanyId(1L);
        when(allocationMapper.selectPage(any(), any())).thenReturn(null);
        var result = service.page(query);
        assertEquals(0, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
        verify(allocationMapper, times(1)).selectPage(any(), any());
    }
}
