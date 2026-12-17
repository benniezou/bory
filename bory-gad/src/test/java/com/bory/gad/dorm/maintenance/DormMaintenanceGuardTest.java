package com.bory.gad.dorm.maintenance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormFacilityMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceConstants;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceActionRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceAssignRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceCompleteRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceStartRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceUpsertRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceVerifyRequest;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceMapper;
import com.bory.gad.dorm.maintenance.service.impl.DormMaintenanceServiceImpl;
import com.bory.gad.dorm.maintenance.service.impl.DormMaintenanceTxService;
import com.bory.gad.dorm.maintenance.vo.DormMaintenanceVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 宿舍维修单守卫：状态机(REPORTED→ASSIGNED→IN_PROGRESS→COMPLETED→VERIFIED，验收 FAILED 返工)，
 * 验收人分离(≠维修责任人/申请人)，可编辑状态限制，取消终态，跨公司隔离，手工编号拒绝与 CAS。
 */
class DormMaintenanceGuardTest extends DormMaintenanceGuardTestBase {

    private DormMaintenanceMapper maintenanceMapper;

    private DormBuildingMapper buildingMapper;

    private DormRoomMapper roomMapper;

    private DormFacilityMapper facilityMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormMaintenanceServiceImpl service;

    @BeforeEach
    void setUp() {
        maintenanceMapper = mock(DormMaintenanceMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        facilityMapper = mock(DormFacilityMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormMaintenanceTxService realTx = new DormMaintenanceTxService(maintenanceMapper, businessHistoryService,
                auditTrail, idempotencyGuard, numberGenerator);
        service = new DormMaintenanceServiceImpl(realTx, maintenanceMapper, buildingMapper, roomMapper,
                facilityMapper, idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormMaintenanceConstants.NUMBER_MAINTENANCE), isNull()))
                .thenReturn("GAD-DM000001");
        when(maintenanceMapper.insert(any(DormMaintenance.class))).thenAnswer(invocation -> {
            DormMaintenance entity = invocation.getArgument(0);
            entity.setId(1001L);
            return 1;
        });
        when(maintenanceMapper.update(isNull(), any())).thenReturn(1);
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(roomMapper.selectById(20L)).thenReturn(room(20L, 1L, 10L));
        when(facilityMapper.selectById(30L)).thenReturn(facility(30L, 1L));
    }

    private static DormBuilding building(long id, long companyId) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        return building;
    }

    private static DormRoom room(long id, long companyId, long buildingId) {
        DormRoom room = new DormRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setBuildingId(buildingId);
        return room;
    }

    private static DormFacility facility(long id, long companyId) {
        DormFacility facility = new DormFacility();
        facility.setId(id);
        facility.setCompanyId(companyId);
        return facility;
    }

    private static DormMaintenance maintenance(long id, long companyId, String status) {
        DormMaintenance maintenance = new DormMaintenance();
        maintenance.setId(id);
        maintenance.setCompanyId(companyId);
        maintenance.setMaintenanceNo("GAD-DM000009");
        maintenance.setBuildingId(10L);
        maintenance.setRoomId(20L);
        maintenance.setApplicantName("张三");
        maintenance.setMaintenanceType("ELECTRIC");
        maintenance.setPriority("NORMAL");
        maintenance.setProblemDescription("灯管损坏");
        maintenance.setReportedAt(LocalDateTime.of(2026, 6, 1, 9, 0));
        maintenance.setStatus(status);
        maintenance.setCreatedBy(7L);
        maintenance.setAssignedTo(8L);
        maintenance.setEstimatedCost(new BigDecimal("100.00"));
        maintenance.setActualCost(new BigDecimal("120.00"));
        maintenance.setCurrencyCode("CNY");
        return maintenance;
    }

    private static DormMaintenanceUpsertRequest upsertRequest() {
        DormMaintenanceUpsertRequest request = new DormMaintenanceUpsertRequest();
        request.setCompanyId(1L);
        request.setBuildingId(10L);
        request.setRoomId(20L);
        request.setFacilityId(30L);
        request.setApplicantEmployeeId(9L);
        request.setApplicantName(" 张三 ");
        request.setMaintenanceType("electric");
        request.setPriority("high");
        request.setProblemDescription(" 灯管损坏 ");
        request.setEstimatedCost(new BigDecimal("100.00"));
        request.setCurrencyCode("cny");
        return request;
    }

    private static DormMaintenanceAssignRequest assignRequest(long assignedTo) {
        DormMaintenanceAssignRequest request = new DormMaintenanceAssignRequest();
        request.setAssignedTo(assignedTo);
        request.setServiceProviderId(66L);
        return request;
    }

    private static DormMaintenanceCompleteRequest completeRequest() {
        DormMaintenanceCompleteRequest request = new DormMaintenanceCompleteRequest();
        request.setMaintenanceResult(" 已更换灯管 ");
        request.setActualCost(new BigDecimal("130.00"));
        request.setCurrencyCode("cny");
        return request;
    }

    private static DormMaintenanceVerifyRequest verifyRequest(String result) {
        DormMaintenanceVerifyRequest request = new DormMaintenanceVerifyRequest();
        request.setVerificationResult(result);
        return request;
    }

    @Test
    void create_rejectsManualNumberAndInvalidLocation_andCreatesWithSystemNumber() {
        DormMaintenanceUpsertRequest manual = upsertRequest();
        manual.setMaintenanceNo("GAD-DM999999");
        ServiceException manualEx = assertThrows(ServiceException.class, () -> service.create(manual, "k"));
        assertEquals("维修单号由系统生成，不允许手工指定", manualEx.getMessage());

        DormMaintenanceUpsertRequest noCurrency = upsertRequest();
        noCurrency.setCurrencyCode(null);
        ServiceException currencyEx = assertThrows(ServiceException.class, () -> service.create(noCurrency, "k"));
        assertEquals("存在维修费用金额时必须填写币种", currencyEx.getMessage());

        DormMaintenanceUpsertRequest negative = upsertRequest();
        negative.setEstimatedCost(new BigDecimal("-1"));
        ServiceException negativeEx = assertThrows(ServiceException.class, () -> service.create(negative, "k"));
        assertEquals("预估费用不能为负数", negativeEx.getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        ServiceException buildingEx = assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k"));
        assertEquals("楼栋不存在或无权访问", buildingEx.getMessage());
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));

        when(roomMapper.selectById(20L)).thenReturn(room(20L, 2L, 10L));
        ServiceException roomCompanyEx = assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k"));
        assertEquals("房间不存在或无权访问", roomCompanyEx.getMessage());
        when(roomMapper.selectById(20L)).thenReturn(room(20L, 1L, 11L));
        ServiceException roomBuildingEx = assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k"));
        assertEquals("房间不属于所选楼栋", roomBuildingEx.getMessage());
        when(roomMapper.selectById(20L)).thenReturn(room(20L, 1L, 10L));

        when(facilityMapper.selectById(30L)).thenReturn(facility(30L, 2L));
        ServiceException facilityEx = assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(), "k"));
        assertEquals("宿舍设施不存在或无权访问", facilityEx.getMessage());
        when(facilityMapper.selectById(30L)).thenReturn(facility(30L, 1L));

        ArgumentCaptor<DormMaintenance> entityCaptor = ArgumentCaptor.forClass(DormMaintenance.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        String id = service.create(upsertRequest(), "k");
        assertEquals("1001", id);
        verify(companyScopeResolver, org.mockito.Mockito.atLeastOnce()).assertWritable(2L, 1L);
        verify(maintenanceMapper).insert(entityCaptor.capture());
        DormMaintenance saved = entityCaptor.getValue();
        assertEquals("GAD-DM000001", saved.getMaintenanceNo());
        assertEquals("REPORTED", saved.getStatus());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("ELECTRIC", saved.getMaintenanceType());
        assertEquals("HIGH", saved.getPriority());
        assertEquals("灯管损坏", saved.getProblemDescription());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("张三", saved.getApplicantName());
        assertNotNull(saved.getReportedAt());
        assertEquals(2L, saved.getCreatedBy());

        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(1001L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), afterCaptor.capture(), anyString(), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"maintenanceNo\":\"GAD-DM000001\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"REPORTED\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("REPORTED"),
                eq(DormMaintenanceConstants.ACTION_CREATE), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_CREATE_REASON));
        verify(idempotencyGuard).record(eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    @Test
    void assignStartComplete_transitionsWriteHistoryAndAudit() {
        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "REPORTED"));

        service.assign(1L, 2001L, assignRequest(55L), "k");
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("REPORTED"), eq("ASSIGNED"),
                eq(DormMaintenanceConstants.ACTION_ASSIGN), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_ASSIGN_REASON));

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "ASSIGNED"));
        DormMaintenanceAssignRequest reassign = assignRequest(56L);
        service.assign(1L, 2001L, reassign, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("ASSIGNED"), eq("ASSIGNED"),
                eq(DormMaintenanceConstants.ACTION_ASSIGN), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_ASSIGN_REASON));

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "ASSIGNED"));
        DormMaintenanceStartRequest startRequest = new DormMaintenanceStartRequest();
        startRequest.setActualStartAt(LocalDateTime.of(2026, 6, 2, 8, 30));
        service.start(1L, 2001L, startRequest, "k");
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("ASSIGNED"), eq("IN_PROGRESS"),
                eq(DormMaintenanceConstants.ACTION_START), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_START_REASON));

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "IN_PROGRESS"));
        service.complete(1L, 2001L, completeRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("IN_PROGRESS"), eq("COMPLETED"),
                eq(DormMaintenanceConstants.ACTION_COMPLETE), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_COMPLETE_REASON));

        ArgumentCaptor<String> changeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService, times(4)).record(eq(1L),
                eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(2001L), changeCaptor.capture(),
                anyString(), afterCaptor.capture(), anyString(), eq(2L));
        assertEquals(List.of(DormBaseConstants.BIZ_CHANGE_STATUS, DormBaseConstants.BIZ_CHANGE_STATUS,
                        DormBaseConstants.BIZ_CHANGE_STATUS, DormBaseConstants.BIZ_CHANGE_COMPLETE),
                changeCaptor.getAllValues());
        assertTrue(afterCaptor.getAllValues().get(0).contains("\"status\":\"ASSIGNED\""));
        assertTrue(afterCaptor.getAllValues().get(0).contains("\"assignedTo\":55"));
        assertTrue(afterCaptor.getAllValues().get(1).contains("\"assignedTo\":56"));
        assertTrue(afterCaptor.getAllValues().get(2).contains("\"status\":\"IN_PROGRESS\""));
        assertTrue(afterCaptor.getAllValues().get(2).contains("\"actualStartAt\":\"2026-06-02 08:30:00\""));
        String completed = afterCaptor.getAllValues().get(3);
        assertTrue(completed.contains("\"status\":\"COMPLETED\""));
        assertTrue(completed.contains("\"maintenanceResult\":\"已更换灯管\""));
        assertTrue(completed.contains("\"actualCost\":\"130.00\""));
        assertTrue(completed.contains("\"completedAt\":"));
    }

    @Test
    void verify_passedMarksVerified_failedReturnsInProgress_andVerifierSeparation() {
        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "COMPLETED"));
        DormMaintenanceVerifyRequest passed = verifyRequest("passed");
        service.verify(1L, 2001L, passed, "k");

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_CONFIRM), anyString(), afterCaptor.capture(), anyString(), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"VERIFIED\""));
        assertTrue(afterCaptor.getValue().contains("\"verificationResult\":\"PASSED\""));
        assertTrue(afterCaptor.getValue().contains("\"verifiedBy\":2"));
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("COMPLETED"), eq("VERIFIED"),
                eq(DormMaintenanceConstants.ACTION_VERIFY), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_VERIFY_REASON));

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "COMPLETED"));
        service.verify(1L, 2001L, verifyRequest("FAILED"), "k");
        ArgumentCaptor<String> failedAfter = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService, times(2)).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE),
                eq(2001L), eq(DormBaseConstants.BIZ_CHANGE_CONFIRM), anyString(), failedAfter.capture(),
                anyString(), eq(2L));
        String failedJson = failedAfter.getAllValues().get(1);
        assertTrue(failedJson.contains("\"status\":\"IN_PROGRESS\""));
        assertTrue(failedJson.contains("\"verificationResult\":\"FAILED\""));
        assertTrue(failedJson.contains("\"verifiedBy\":null"));
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("COMPLETED"), eq("IN_PROGRESS"),
                eq(DormMaintenanceConstants.ACTION_VERIFY), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_VERIFY_REASON));

        setOperator(8L);
        ServiceException assignedEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 2001L, verifyRequest("PASSED"), "k2"));
        assertEquals("验收人不得为维修责任人", assignedEx.getMessage());

        setOperator(7L);
        ServiceException createdEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 2001L, verifyRequest("PASSED"), "k2"));
        assertEquals("验收人不得为维修申请人", createdEx.getMessage());

        setOperator(2L);
        ServiceException resultEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 2001L, verifyRequest("UNKNOWN"), "k2"));
        assertEquals("验收结果不正确：UNKNOWN", resultEx.getMessage());

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "IN_PROGRESS"));
        ServiceException statusEx = assertThrows(ServiceException.class,
                () -> service.verify(1L, 2001L, verifyRequest("PASSED"), "k2"));
        assertEquals("仅已完成(COMPLETED)状态的维修单可验收", statusEx.getMessage());
    }

    @Test
    void transitionAndEditAndCancelGuards() {
        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "IN_PROGRESS"));
        ServiceException assignEx = assertThrows(ServiceException.class,
                () -> service.assign(1L, 2001L, assignRequest(55L), "k"));
        assertEquals("仅待受理(REPORTED)或已指派(ASSIGNED)状态的维修单可指派", assignEx.getMessage());
        ServiceException missingAssignee = assertThrows(ServiceException.class,
                () -> service.assign(1L, 2001L, new DormMaintenanceAssignRequest(), "k"));
        assertEquals("维修责任人不能为空", missingAssignee.getMessage());

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "REPORTED"));
        ServiceException startEx = assertThrows(ServiceException.class,
                () -> service.start(1L, 2001L, new DormMaintenanceStartRequest(), "k"));
        assertEquals("仅已指派(ASSIGNED)状态的维修单可开始维修", startEx.getMessage());

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "ASSIGNED"));
        ServiceException completeEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 2001L, completeRequest(), "k"));
        assertEquals("仅维修中(IN_PROGRESS)状态的维修单可完成维修", completeEx.getMessage());
        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "IN_PROGRESS"));
        DormMaintenanceCompleteRequest blankResult = completeRequest();
        blankResult.setMaintenanceResult("  ");
        ServiceException resultEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 2001L, blankResult, "k"));
        assertEquals("维修结果不能为空", resultEx.getMessage());
        DormMaintenanceCompleteRequest negativeCost = completeRequest();
        negativeCost.setActualCost(new BigDecimal("-5"));
        ServiceException costEx = assertThrows(ServiceException.class,
                () -> service.complete(1L, 2001L, negativeCost, "k"));
        assertEquals("实际费用不能为负数", costEx.getMessage());

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "VERIFIED"));
        ServiceException verifiedCancelEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 2001L, new DormMaintenanceActionRequest(), "k"));
        assertEquals("已验收的维修单不允许取消", verifiedCancelEx.getMessage());

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "CANCELLED"));
        ServiceException cancelledCancelEx = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 2001L, new DormMaintenanceActionRequest(), "k"));
        assertEquals("维修单已取消，不允许重复取消", cancelledCancelEx.getMessage());

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "COMPLETED"));
        service.cancel(1L, 2001L, new DormMaintenanceActionRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("COMPLETED"), eq("CANCELLED"),
                eq(DormMaintenanceConstants.ACTION_CANCEL), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_CANCEL_REASON));
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_CANCEL), anyString(), afterCaptor.capture(), anyString(), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"CANCELLED\""));

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "COMPLETED"));
        ServiceException editCompletedEx = assertThrows(ServiceException.class,
                () -> service.update(2001L, upsertRequest(), "k"));
        assertEquals("仅待受理/已指派/维修中状态的维修单可修改", editCompletedEx.getMessage());
    }

    @Test
    void update_allowedStatusesWriteUpdateHistoryAndAudit() {
        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "REPORTED"));
        DormMaintenanceUpsertRequest request = upsertRequest();
        request.setProblemDescription(" 水管漏水 ");
        request.setMaintenanceType("water");
        request.setPriority("urgent");
        request.setEstimatedCost(new BigDecimal("200.00"));
        request.setActualCost(null);
        request.setCurrencyCode("usd");

        service.update(2001L, request, "k");

        verify(maintenanceMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_MAINTENANCE), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                anyString(), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"problemDescription\":\"灯管损坏\""));
        assertTrue(afterCaptor.getValue().contains("\"problemDescription\":\"水管漏水\""));
        assertTrue(afterCaptor.getValue().contains("\"maintenanceType\":\"WATER\""));
        assertTrue(afterCaptor.getValue().contains("\"priority\":\"URGENT\""));
        assertTrue(afterCaptor.getValue().contains("\"currencyCode\":\"USD\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormMaintenanceConstants.BIZ_MAINTENANCE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("REPORTED"), eq("REPORTED"),
                eq(DormMaintenanceConstants.ACTION_UPDATE), eq(operator),
                eq(DormMaintenanceConstants.DEFAULT_UPDATE_REASON));

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "IN_PROGRESS"));
        service.update(2001L, upsertRequest(), "k2");
        verify(maintenanceMapper, times(2)).update(isNull(), any());
    }

    @Test
    void update_replaySkipsWrite_andCrossCompanyIsolationAndResolveCompanyMismatch() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        service.update(2001L, upsertRequest(), "k");
        verify(maintenanceMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(maintenanceMapper.selectById(3001L)).thenReturn(maintenance(3001L, 2L, "REPORTED"));
        ServiceException detailEx = assertThrows(ServiceException.class, () -> service.detail(1L, 3001L));
        assertEquals("维修单不存在或无权访问", detailEx.getMessage());

        ServiceException assignCompanyEx = assertThrows(ServiceException.class,
                () -> service.assign(1L, 3001L, assignRequest(55L), "k2"));
        assertEquals("维修单不存在或无权访问", assignCompanyEx.getMessage());

        DormMaintenanceAssignRequest bodyCompany2 = assignRequest(55L);
        bodyCompany2.setCompanyId(2L);
        ServiceException mismatchEx = assertThrows(ServiceException.class,
                () -> service.assign(1L, 2001L, bodyCompany2, "k2"));
        assertEquals("请求体公司ID与路径公司ID不一致", mismatchEx.getMessage());

        ServiceException missingCompanyEx = assertThrows(ServiceException.class,
                () -> service.assign(null, 2001L, assignRequest(55L), "k2"));
        assertEquals("缺少公司ID", missingCompanyEx.getMessage());

        ServiceException missingIdEx = assertThrows(ServiceException.class, () -> service.detail(1L, null));
        assertEquals("维修单ID不能为空", missingIdEx.getMessage());
    }

    @Test
    void casFailureThrowsConflict_andDoesNotRecordIdempotency() {
        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "REPORTED"));
        when(maintenanceMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.assign(1L, 2001L, assignRequest(55L), "k"));
        assertTrue(ex.getMessage().contains("宿舍维修单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void pageAndDetail_enforceCompanyAndFormatVO() {
        ServiceException nullQuery = assertThrows(ServiceException.class, () -> service.page(null));
        assertEquals("查询条件不能为空", nullQuery.getMessage());

        DormMaintenanceQuery missingCompany = new DormMaintenanceQuery();
        ServiceException companyEx = assertThrows(ServiceException.class, () -> service.page(missingCompany));
        assertEquals("缺少公司ID", companyEx.getMessage());

        when(maintenanceMapper.selectById(2001L)).thenReturn(maintenance(2001L, 1L, "REPORTED"));
        DormMaintenanceVO detail = service.detail(1L, 2001L);
        assertEquals("2001", detail.getId());
        assertEquals("1", detail.getCompanyId());
        assertEquals("10", detail.getBuildingId());
        assertEquals("20", detail.getRoomId());
        assertEquals("2026-06-01 09:00:00", detail.getReportedAt());
        assertEquals("100.00", detail.getEstimatedCost());
        assertEquals("REPORTED", detail.getStatus());
        assertNull(detail.getVerifiedBy());

        DormMaintenanceQuery query = new DormMaintenanceQuery();
        query.setCompanyId(1L);
        query.setStatus("reported");
        query.setPriority("normal");
        query.setMaintenanceType("electric");
        query.setKeyword(" GAD-DM ");
        query.setReportedFrom(LocalDateTime.of(2026, 6, 1, 0, 0));
        query.setReportedTo(LocalDateTime.of(2026, 6, 30, 23, 59));
        Page<DormMaintenance> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(maintenance(2001L, 1L, "REPORTED")));
        when(maintenanceMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("2001", result.getRecords().get(0).getId());
        assertEquals("1", result.getRecords().get(0).getCompanyId());
        assertEquals("2026-06-01 09:00:00", result.getRecords().get(0).getReportedAt());
        verify(maintenanceMapper).selectPage(any(), any());
    }
}
