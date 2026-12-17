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
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.domain.DormTransfer;
import com.bory.gad.dorm.residence.dto.DormTransferActionRequest;
import com.bory.gad.dorm.residence.dto.DormTransferConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormTransferUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import com.bory.gad.dorm.residence.mapper.DormTransferMapper;
import com.bory.gad.dorm.residence.service.impl.DormTransferServiceImpl;
import com.bory.gad.dorm.residence.service.impl.DormTransferTxService;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 调宿守卫：状态机、目标房间性别校验、完成调宿锁序房间→床位→分配行锁、床位/房间/历史联动与 CAS。 */
class DormTransferGuardTest extends DormResidenceGuardTestBase {

    private DormTransferTxService txMock;

    private DormTransferTxService realTx;

    private DormTransferMapper transferMapper;

    private DormAllocationMapper allocationMapper;

    private DormApplicationMapper applicationMapper;

    private DormRoomMapper roomMapper;

    private DormBedMapper bedMapper;

    private DormResidentHistoryMapper historyMapper;

    private IDormMasterHistoryService masterHistoryService;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormTransferServiceImpl service;

    @BeforeEach
    void setUp() {
        txMock = mock(DormTransferTxService.class);
        transferMapper = mock(DormTransferMapper.class);
        allocationMapper = mock(DormAllocationMapper.class);
        applicationMapper = mock(DormApplicationMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        bedMapper = mock(DormBedMapper.class);
        historyMapper = mock(DormResidentHistoryMapper.class);
        masterHistoryService = mock(IDormMasterHistoryService.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        realTx = new DormTransferTxService(transferMapper, allocationMapper, applicationMapper, roomMapper,
                bedMapper, historyMapper, masterHistoryService, businessHistoryService, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new DormTransferServiceImpl(txMock, transferMapper, allocationMapper, applicationMapper,
                roomMapper, bedMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormResidenceConstants.NUMBER_TRANSFER), isNull()))
                .thenReturn("GAD-DT000001");
        when(transferMapper.update(isNull(), any())).thenReturn(1);
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(bedMapper.update(isNull(), any())).thenReturn(1);
        when(roomMapper.update(isNull(), any())).thenReturn(1);
        when(historyMapper.update(isNull(), any())).thenReturn(1);
    }

    private static DormRoom room(long id, long buildingId, String status, int cap, int occ,
                                 String genderPolicy) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(1L);
        room.setBuildingId(buildingId);
        room.setRoomCode("R-" + id);
        room.setRoomName("房间" + id);
        room.setGenderPolicy(genderPolicy);
        room.setCapacity(cap);
        room.setCurrentOccupancy(occ);
        room.setStatus(status);
        return room;
    }

    private static DormBed bed(long id, long buildingId, long roomId, String status) {
        DormBed bed = new DormBed();
        bed.setId(id);
        bed.setCompanyId(1L);
        bed.setBuildingId(buildingId);
        bed.setRoomId(roomId);
        bed.setBedCode("B-" + id);
        bed.setBedName("床位" + id);
        bed.setBedSequence(1);
        bed.setStatus(status);
        return bed;
    }

    private static DormAllocation checkedInAllocation(Long applicationId) {
        DormAllocation allocation = new DormAllocation();
        allocation.setId(500L);
        allocation.setCompanyId(1L);
        allocation.setApplicationId(applicationId);
        allocation.setEmployeeId(9L);
        allocation.setEmployeeName("张三");
        allocation.setBuildingId(1L);
        allocation.setRoomId(30L);
        allocation.setBedId(300L);
        allocation.setStatus("CHECKED_IN");
        return allocation;
    }

    private static DormTransfer confirmedTransfer() {
        DormTransfer transfer = new DormTransfer();
        transfer.setId(800L);
        transfer.setCompanyId(1L);
        transfer.setTransferNo("GAD-DT000009");
        transfer.setAllocationId(500L);
        transfer.setEmployeeId(9L);
        transfer.setSourceBuildingId(1L);
        transfer.setSourceRoomId(30L);
        transfer.setSourceBedId(300L);
        transfer.setTargetBuildingId(1L);
        transfer.setTargetRoomId(10L);
        transfer.setTargetBedId(100L);
        transfer.setStatus("CONFIRMED");
        transfer.setCreatedBy(1L);
        transfer.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        transfer.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        return transfer;
    }

    private static DormTransfer transferWithStatus(String status) {
        DormTransfer transfer = confirmedTransfer();
        transfer.setStatus(status);
        return transfer;
    }

    private static final class Fixture {
        private DormTransfer transfer;
        private DormAllocation allocation;
        private DormRoom sourceRoom;
        private DormRoom targetRoom;
        private DormBed sourceBed;
        private DormBed targetBed;
    }

    /** 标准跨房间调宿场景：目标房间容量 1 便于断言 FULL 状态同步。 */
    private Fixture prepareComplete() {
        Fixture fixture = new Fixture();
        fixture.transfer = confirmedTransfer();
        fixture.allocation = checkedInAllocation(null);
        fixture.sourceRoom = room(30L, 1L, "AVAILABLE", 2, 1, "UNRESTRICTED");
        fixture.targetRoom = room(10L, 1L, "AVAILABLE", 1, 0, "UNRESTRICTED");
        fixture.sourceBed = bed(300L, 1L, 30L, "OCCUPIED");
        fixture.targetBed = bed(100L, 1L, 10L, "AVAILABLE");
        when(roomMapper.lockById(10L)).thenReturn(fixture.targetRoom);
        when(roomMapper.lockById(30L)).thenReturn(fixture.sourceRoom);
        when(bedMapper.lockById(100L)).thenReturn(fixture.targetBed);
        when(bedMapper.lockById(300L)).thenReturn(fixture.sourceBed);
        when(allocationMapper.lockById(500L)).thenReturn(fixture.allocation);
        when(allocationMapper.selectCount(any())).thenReturn(0L);
        when(historyMapper.insert(any(DormResidentHistory.class))).thenAnswer(inv -> {
            DormResidentHistory history = inv.getArgument(0);
            history.setId(900L);
            return 1;
        });
        return fixture;
    }

    private DormTransferUpsertRequest createRequest() {
        DormTransferUpsertRequest request = new DormTransferUpsertRequest();
        request.setCompanyId(1L);
        request.setAllocationId(500L);
        request.setTargetBuildingId(1L);
        request.setTargetRoomId(10L);
        request.setTargetBedId(100L);
        request.setPlannedTransferAt(LocalDateTime.of(2026, 7, 1, 9, 0));
        request.setTransferReason(" 工作调整 ");
        return request;
    }

    private void stubTargetRoom() {
        when(roomMapper.selectById(10L)).thenReturn(
                room(10L, 1L, "AVAILABLE", 2, 0, "UNRESTRICTED"));
        when(bedMapper.selectById(100L)).thenReturn(bed(100L, 1L, 10L, "AVAILABLE"));
    }

    @Test
    void stateTransitionMatrixProtectsTerminalStates() {
        assertTrue(DormResidenceConstants.canTransitTransfer("DRAFT", "SUBMITTED"));
        assertTrue(DormResidenceConstants.canTransitTransfer("SUBMITTED", "CONFIRMED"));
        assertTrue(DormResidenceConstants.canTransitTransfer("SUBMITTED", "REJECTED"));
        assertTrue(DormResidenceConstants.canTransitTransfer("SUBMITTED", "DRAFT"));
        assertTrue(DormResidenceConstants.canTransitTransfer("CONFIRMED", "COMPLETED"));
        assertTrue(DormResidenceConstants.canTransitTransfer("CONFIRMED", "CANCELLED"));
        assertTrue(DormResidenceConstants.canTransitTransfer("REJECTED", "SUBMITTED"));
        assertFalse(DormResidenceConstants.canTransitTransfer("DRAFT", "CONFIRMED"));
        assertFalse(DormResidenceConstants.canTransitTransfer("COMPLETED", "CANCELLED"));
        assertFalse(DormResidenceConstants.canTransitTransfer("CANCELLED", "DRAFT"));
        assertFalse(DormResidenceConstants.canTransitTransfer("REJECTED", "COMPLETED"));
    }

    @Test
    void create_rejectsManualNoAndValidatesAllocationAndTarget() {
        DormTransferUpsertRequest manual = createRequest();
        manual.setTransferNo("GAD-DT999999");
        ServiceException manualEx = assertThrows(ServiceException.class,
                () -> service.create(manual, "k"));
        assertEquals("调宿单号由系统生成，不允许手工指定", manualEx.getMessage());

        when(allocationMapper.selectById(500L)).thenReturn(checkedInAllocation(null));
        stubTargetRoom();

        DormTransferUpsertRequest sourceMismatch = createRequest();
        sourceMismatch.setSourceBedId(301L);
        ServiceException sourceEx = assertThrows(ServiceException.class,
                () -> service.create(sourceMismatch, "k"));
        assertEquals("调宿源床位与入住分配不一致", sourceEx.getMessage());

        DormTransferUpsertRequest sameBed = createRequest();
        sameBed.setTargetBedId(300L);
        when(bedMapper.selectById(300L)).thenReturn(bed(300L, 1L, 30L, "OCCUPIED"));
        ServiceException sameEx = assertThrows(ServiceException.class,
                () -> service.create(sameBed, "k"));
        assertEquals("目标床位不能与源床位相同", sameEx.getMessage());

        when(bedMapper.selectById(100L)).thenReturn(bed(100L, 1L, 11L, "AVAILABLE"));
        ServiceException mismatchEx = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("目标床位与目标房间/楼栋归属不一致", mismatchEx.getMessage());

        DormAllocation reserved = checkedInAllocation(null);
        reserved.setStatus("RESERVED");
        when(allocationMapper.selectById(500L)).thenReturn(reserved);
        ServiceException stateEx = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("入住分配不是已入住(CHECKED_IN)状态，不能调宿", stateEx.getMessage());
    }

    @Test
    void create_validatesGenderPolicyAgainstApplicationGender() {
        DormAllocation allocation = checkedInAllocation(300L);
        when(allocationMapper.selectById(500L)).thenReturn(allocation);
        DormRoom femaleRoom = room(10L, 1L, "AVAILABLE", 2, 0, "FEMALE");
        when(roomMapper.selectById(10L)).thenReturn(femaleRoom);
        when(bedMapper.selectById(100L)).thenReturn(bed(100L, 1L, 10L, "AVAILABLE"));
        DormApplication application = new DormApplication();
        application.setId(300L);
        application.setCompanyId(1L);
        application.setGender("MALE");
        when(applicationMapper.selectById(300L)).thenReturn(application);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("员工性别与目标房间性别策略不一致", ex.getMessage());
        verify(txMock, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_buildsSourceFromAllocationAndDelegatesToTx() {
        when(allocationMapper.selectById(500L)).thenReturn(checkedInAllocation(null));
        stubTargetRoom();
        when(txMock.create(any(DormTransfer.class), anyString(), any(), eq("k"), anyString()))
                .thenReturn(800L);
        assertEquals("800", service.create(createRequest(), "k"));
        ArgumentCaptor<DormTransfer> captor = ArgumentCaptor.forClass(DormTransfer.class);
        verify(txMock).create(captor.capture(), anyString(), eq(operator), eq("k"), anyString());
        DormTransfer saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(500L, saved.getAllocationId());
        assertEquals(9L, saved.getEmployeeId());
        assertEquals(1L, saved.getSourceBuildingId());
        assertEquals(30L, saved.getSourceRoomId());
        assertEquals(300L, saved.getSourceBedId());
        assertEquals(1L, saved.getTargetBuildingId());
        assertEquals(10L, saved.getTargetRoomId());
        assertEquals(100L, saved.getTargetBedId());
        assertEquals("工作调整", saved.getTransferReason());
        assertEquals(LocalDateTime.of(2026, 7, 1, 9, 0), saved.getPlannedTransferAt());
    }

    @Test
    void submitConfirmCancelComplete_serviceGuards() {
        when(transferMapper.selectById(800L)).thenReturn(transferWithStatus("DRAFT"));
        service.submit(1L, 800L, "k");
        verify(txMock).submit(any(DormTransfer.class), anyString(), eq(operator), eq("k"), anyString());

        when(transferMapper.selectById(801L)).thenReturn(transferWithStatus("SUBMITTED"));
        DormTransferConfirmRequest confirmRequest = new DormTransferConfirmRequest();
        confirmRequest.setConfirmResult("approved");
        confirmRequest.setConfirmComment(" 同意 ");
        service.confirm(1L, 801L, confirmRequest, "k");
        verify(txMock).confirm(any(DormTransfer.class), eq("APPROVED"), eq("同意"), anyString(),
                eq(operator), eq("k"), anyString());

        when(transferMapper.selectById(802L)).thenReturn(transferWithStatus("CONFIRMED"));
        service.complete(1L, 802L, new DormTransferActionRequest(), "k");
        verify(txMock).complete(any(DormTransfer.class), eq("完成调宿"), eq(operator), eq("k"), anyString());

        when(transferMapper.selectById(803L)).thenReturn(transferWithStatus("DRAFT"));
        ServiceException completeEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 803L, new DormTransferActionRequest(), "k"));
        assertEquals("仅已确认(CONFIRMED)的调宿申请可完成调宿", completeEx.getMessage());

        when(transferMapper.selectById(804L)).thenReturn(transferWithStatus("COMPLETED"));
        ServiceException cancelEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 804L, new DormTransferActionRequest(), "k"));
        assertEquals("当前状态不允许取消调宿申请", cancelEx.getMessage());

        ServiceException cross = assertThrows(ServiceException.class,
                () -> service.detail(2L, 800L));
        assertEquals("调宿申请不存在或无权访问", cross.getMessage());
    }

    @Test
    void update_onlyDraftAllowedAndImmutableAllocationEmployeeSource() {
        when(transferMapper.selectById(800L)).thenReturn(transferWithStatus("SENT"));
        ServiceException draftEx = assertThrows(ServiceException.class,
                () -> service.update(800L, createRequest(), "k"));
        assertEquals("仅草稿(DRAFT)状态的调宿申请可修改", draftEx.getMessage());

        when(transferMapper.selectById(805L)).thenReturn(transferWithStatus("DRAFT"));
        DormTransferUpsertRequest allocationChange = createRequest();
        allocationChange.setAllocationId(501L);
        ServiceException allocationEx = assertThrows(ServiceException.class,
                () -> service.update(805L, allocationChange, "k"));
        assertEquals("调宿申请入住分配不允许修改", allocationEx.getMessage());

        DormTransferUpsertRequest employeeChange = createRequest();
        employeeChange.setEmployeeId(10L);
        ServiceException employeeEx = assertThrows(ServiceException.class,
                () -> service.update(805L, employeeChange, "k"));
        assertEquals("调宿申请员工不允许修改", employeeEx.getMessage());

        DormAllocation allocation = checkedInAllocation(null);
        when(allocationMapper.selectById(500L)).thenReturn(allocation);
        stubTargetRoom();
        service.update(805L, createRequest(), "k");
        verify(txMock).update(any(DormTransfer.class), any(DormTransfer.class), anyString(), eq(operator),
                eq("k"), anyString());
    }

    @Test
    void txCreate_generatesNumberAndStartsInDraft() {
        when(transferMapper.insert(any(DormTransfer.class))).thenAnswer(inv -> {
            DormTransfer saved = inv.getArgument(0);
            saved.setId(800L);
            return 1;
        });
        DormTransfer transfer = confirmedTransfer();
        transfer.setStatus(null);
        String reason = DormResidenceConstants.DEFAULT_TRANSFER_CREATE_REASON;
        Long id = realTx.create(transfer, reason, operator, "k", "fp");
        assertEquals(800L, id);
        assertEquals("GAD-DT000001", transfer.getTransferNo());
        assertEquals("DRAFT", transfer.getStatus());
        assertEquals(2L, transfer.getCreatedBy());
        verify(numberGenerator).next(DormResidenceConstants.NUMBER_TRANSFER, null);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_TRANSFER), eq(800L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(), eq(reason), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_TRANSFER), eq(800L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"),
                eq(DormResidenceConstants.ACTION_CREATE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_TRANSFER), eq("k"), eq("fp"),
                eq(800L), eq(1L), eq(2L));
    }

    @Test
    void txConfirm_mapsApprovedRejectedReturnedResults() {
        DormTransfer submitted = transferWithStatus("SUBMITTED");
        realTx.confirm(submitted, "APPROVED", "同意", "确认", operator, "k", "fp1");
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_TRANSFER), eq(800L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("CONFIRMED"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq("确认"));

        realTx.confirm(submitted, "REJECTED", "拒绝", "确认", operator, "k", "fp2");
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_TRANSFER), eq(800L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("REJECTED"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq("确认"));

        realTx.confirm(submitted, "RETURNED", "退回", "确认", operator, "k", "fp3");
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_TRANSFER), eq(800L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("DRAFT"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq("确认"));
    }

    @Test
    void complete_crossRoomLocksInOrderMovesBedsAndRoomsEndsHistoryAndAppendsTransferHistory() {
        Fixture f = prepareComplete();
        String reason = DormResidenceConstants.DEFAULT_TRANSFER_COMPLETE_REASON;
        realTx.complete(f.transfer, reason, operator, "k", "fp-complete");

        InOrder lockOrder = inOrder(roomMapper, bedMapper, allocationMapper);
        lockOrder.verify(roomMapper).lockById(10L);
        lockOrder.verify(roomMapper).lockById(30L);
        lockOrder.verify(bedMapper).lockById(100L);
        lockOrder.verify(bedMapper).lockById(300L);
        lockOrder.verify(allocationMapper).lockById(500L);

        verify(transferMapper).update(isNull(), any());
        verify(allocationMapper).update(isNull(), any());
        verify(bedMapper, times(2)).update(isNull(), any());
        verify(roomMapper, times(2)).update(isNull(), any());

        ArgumentCaptor<String> sourceBedAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_BED), eq(300L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), sourceBedAfter.capture(), eq(reason), eq(2L));
        assertTrue(sourceBedAfter.getValue().contains("\"status\":\"AVAILABLE\""));
        ArgumentCaptor<String> targetBedAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_BED), eq(100L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), targetBedAfter.capture(), eq(reason), eq(2L));
        assertTrue(targetBedAfter.getValue().contains("\"status\":\"OCCUPIED\""));
        ArgumentCaptor<String> sourceRoomAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_ROOM), eq(30L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), sourceRoomAfter.capture(), eq(reason), eq(2L));
        assertTrue(sourceRoomAfter.getValue().contains("\"currentOccupancy\":0"));
        assertTrue(sourceRoomAfter.getValue().contains("\"status\":\"AVAILABLE\""));
        ArgumentCaptor<String> targetRoomAfter = ArgumentCaptor.forClass(String.class);
        verify(masterHistoryService).record(eq(1L), eq(DormBaseConstants.OBJECT_ROOM), eq(10L),
                eq(DormBaseConstants.CHANGE_STATUS), anyString(), targetRoomAfter.capture(), eq(reason), eq(2L));
        assertTrue(targetRoomAfter.getValue().contains("\"currentOccupancy\":1"));
        assertTrue(targetRoomAfter.getValue().contains("\"status\":\"FULL\""));

        verify(historyMapper).update(isNull(), any());
        ArgumentCaptor<DormResidentHistory> historyCaptor =
                ArgumentCaptor.forClass(DormResidentHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        DormResidentHistory history = historyCaptor.getValue();
        assertEquals("TRANSFER", history.getRelationType());
        assertEquals(500L, history.getAllocationId());
        assertEquals(9L, history.getEmployeeId());
        assertEquals(1L, history.getBuildingId());
        assertEquals(10L, history.getRoomId());
        assertEquals(100L, history.getBedId());
        assertTrue(history.getEffectiveFrom() != null);
        assertNull(history.getEffectiveTo());
        assertEquals(reason, history.getChangeReason());
        assertEquals(2L, history.getOperatorId());

        ArgumentCaptor<String> allocationAfter = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_ALLOCATION), eq(500L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), anyString(), allocationAfter.capture(), eq(reason),
                eq(2L));
        assertTrue(allocationAfter.getValue().contains("\"roomId\":10"));
        assertTrue(allocationAfter.getValue().contains("\"bedId\":100"));
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_TRANSFER), eq(800L),
                eq(DormBaseConstants.BIZ_CHANGE_COMPLETE), anyString(), anyString(), eq(reason), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_TRANSFER), eq(800L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("COMPLETED"),
                eq(DormResidenceConstants.ACTION_COMPLETE), eq(operator), eq(reason));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_ALLOCATION), eq(500L),
                eq(StatusLog.DIM_BUSINESS), eq("CHECKED_IN"), eq("CHECKED_IN"),
                eq(DormResidenceConstants.ACTION_UPDATE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_TRANSFER), eq("k"), eq("fp-complete"),
                eq(800L), eq(1L), eq(2L));
    }

    @Test
    void complete_sameRoomLocksOnceAndSkipsRoomUpdateAndHistory() {
        Fixture f = prepareComplete();
        f.transfer.setSourceRoomId(10L);
        f.transfer.setSourceBedId(300L);
        f.allocation.setRoomId(10L);
        f.allocation.setBedId(300L);
        f.sourceRoom = room(10L, 1L, "AVAILABLE", 3, 1, "UNRESTRICTED");
        f.sourceBed = bed(300L, 1L, 10L, "OCCUPIED");
        when(roomMapper.lockById(10L)).thenReturn(f.sourceRoom);
        when(bedMapper.lockById(300L)).thenReturn(f.sourceBed);

        realTx.complete(f.transfer, "同房间调宿", operator, "k", "fp");

        verify(roomMapper, times(1)).lockById(10L);
        verify(roomMapper, never()).lockById(30L);
        verify(roomMapper, never()).update(isNull(), any());
        verify(masterHistoryService, never()).record(eq(1L), eq(DormBaseConstants.OBJECT_ROOM), any(),
                anyString(), any(), any(), anyString(), any());
        verify(bedMapper, times(2)).update(isNull(), any());
        ArgumentCaptor<DormResidentHistory> historyCaptor =
                ArgumentCaptor.forClass(DormResidentHistory.class);
        verify(historyMapper).insert(historyCaptor.capture());
        assertEquals("TRANSFER", historyCaptor.getValue().getRelationType());
        assertEquals(10L, historyCaptor.getValue().getRoomId());
        assertEquals(100L, historyCaptor.getValue().getBedId());
    }

    @Test
    void complete_rejectsBedStateAndAllocationMismatch() {
        Fixture stateFixture = prepareComplete();
        stateFixture.targetBed.setStatus("OCCUPIED");
        ServiceException targetEx = assertThrows(ServiceException.class,
                () -> realTx.complete(stateFixture.transfer, "调宿", operator, "k", "fp"));
        assertEquals("目标床位当前状态不允许调入：OCCUPIED", targetEx.getMessage());

        Fixture staleFixture = prepareComplete();
        staleFixture.allocation.setBedId(999L);
        ServiceException staleEx = assertThrows(ServiceException.class,
                () -> realTx.complete(staleFixture.transfer, "调宿", operator, "k", "fp"));
        assertEquals("入住分配当前床位已变更，请刷新后重试", staleEx.getMessage());

        Fixture allocationFixture = prepareComplete();
        allocationFixture.allocation.setStatus("RESERVED");
        ServiceException stateEx = assertThrows(ServiceException.class,
                () -> realTx.complete(allocationFixture.transfer, "调宿", operator, "k", "fp"));
        assertEquals("入住分配不是已入住(CHECKED_IN)状态，无法完成调宿", stateEx.getMessage());
    }

    @Test
    void complete_rejectsSameBedActiveTargetAllocationAndMissingHistory() {
        Fixture sameFixture = prepareComplete();
        sameFixture.transfer.setTargetBedId(300L);
        ServiceException sameEx = assertThrows(ServiceException.class,
                () -> realTx.complete(sameFixture.transfer, "调宿", operator, "k", "fp"));
        assertEquals("目标床位不能与源床位相同", sameEx.getMessage());

        Fixture activeFixture = prepareComplete();
        when(allocationMapper.selectCount(any())).thenReturn(1L);
        ServiceException activeEx = assertThrows(ServiceException.class,
                () -> realTx.complete(activeFixture.transfer, "调宿", operator, "k", "fp"));
        assertEquals("目标床位已存在有效入住分配", activeEx.getMessage());

        Fixture historyFixture = prepareComplete();
        when(historyMapper.update(isNull(), any())).thenReturn(0);
        ServiceException historyEx = assertThrows(ServiceException.class,
                () -> realTx.complete(historyFixture.transfer, "调宿", operator, "k", "fp"));
        assertEquals("当前入住关系历史不存在或已结束，无法完成调宿", historyEx.getMessage());
        verify(historyMapper, never()).insert(any(DormResidentHistory.class));
    }

    @Test
    void complete_rejectsGenderPolicyMismatchFromLinkedApplication() {
        Fixture f = prepareComplete();
        f.allocation.setApplicationId(300L);
        f.targetRoom.setGenderPolicy("FEMALE");
        DormApplication application = new DormApplication();
        application.setId(300L);
        application.setCompanyId(1L);
        application.setGender("MALE");
        when(applicationMapper.selectById(300L)).thenReturn(application);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.complete(f.transfer, "调宿", operator, "k", "fp"));
        assertEquals("员工性别与目标房间性别策略不一致", ex.getMessage());
        verify(transferMapper, never()).update(isNull(), any());
    }

    @Test
    void complete_casZeroRowsThrows() {
        Fixture f = prepareComplete();
        when(transferMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.complete(f.transfer, "调宿", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("调宿申请"));
        verify(allocationMapper, never()).update(isNull(), any());
        verify(historyMapper, never()).insert(any(DormResidentHistory.class));
    }
}
