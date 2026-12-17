package com.bory.gad.dorm.daily;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormVisitor;
import com.bory.gad.dorm.daily.dto.DormVisitorActionRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorArriveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorLeaveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorQuery;
import com.bory.gad.dorm.daily.dto.DormVisitorUpsertRequest;
import com.bory.gad.dorm.daily.mapper.DormVisitorMapper;
import com.bory.gad.dorm.daily.service.impl.DormVisitorServiceImpl;
import com.bory.gad.dorm.daily.service.impl.DormVisitorTxService;
import com.bory.gad.dorm.daily.vo.DormVisitorVO;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 宿舍访客登记守卫：发号 GAD_DORM_VISITOR 拒绝手工编号、被访员工 CHECKED_IN 在住分配与楼栋/房间一致性校验、
 * 状态机 REGISTERED→CONFIRMED（确认人≠登记人/被访员工）→ARRIVED→LEFT 与拒绝/取消/终态拦截、
 * 仅 REGISTERED 可编辑且被访员工/楼栋/房间/登记人不可变、离开时间不早于到达时间、
 * 公司隔离、CAS 冲突与 gad_status_log 审计（businessType=GAD_DORM_VISITOR）。
 */
class DormVisitorGuardTest extends DormDailyGuardTestBase {

    private DormVisitorMapper visitorMapper;

    private DormBuildingMapper buildingMapper;

    private DormRoomMapper roomMapper;

    private DormAllocationMapper allocationMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormVisitorServiceImpl service;

    @BeforeEach
    void setUp() {
        visitorMapper = mock(DormVisitorMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        allocationMapper = mock(DormAllocationMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormVisitorTxService realTx = new DormVisitorTxService(visitorMapper, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new DormVisitorServiceImpl(realTx, visitorMapper, buildingMapper, roomMapper,
                allocationMapper, idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormDailyConstants.NUMBER_VISITOR), isNull())).thenReturn("GAD-DV000001");
        when(visitorMapper.insert(any(DormVisitor.class))).thenAnswer(invocation -> {
            DormVisitor entity = invocation.getArgument(0);
            entity.setId(1001L);
            return 1;
        });
        when(visitorMapper.update(isNull(), any())).thenReturn(1);
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(roomMapper.selectById(20L)).thenReturn(room(20L, 1L, 10L));
        when(allocationMapper.selectList(any())).thenReturn(List.of(allocation(1L, 1L, 10L, 20L)));
    }

    // ------------------------------------------------------------ 夹具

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

    private static DormAllocation allocation(long id, long companyId, long buildingId, long roomId) {
        DormAllocation allocation = new DormAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setEmployeeId(5001L);
        allocation.setBuildingId(buildingId);
        allocation.setRoomId(roomId);
        allocation.setStatus(DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN);
        return allocation;
    }

    private static DormVisitor visitor(long id, long companyId, String status) {
        DormVisitor visitor = new DormVisitor();
        visitor.setId(id);
        visitor.setCompanyId(companyId);
        visitor.setVisitorRecordNo("GAD-DV000001");
        visitor.setResidentEmployeeId(5001L);
        visitor.setVisitorName("李访客");
        visitor.setVisitorMobile("13800000000");
        visitor.setVisitorOrg("访客单位");
        visitor.setRelationshipDesc("朋友");
        visitor.setBuildingId(10L);
        visitor.setRoomId(20L);
        visitor.setVisitReason("探访");
        visitor.setStatus(status);
        visitor.setRecordedBy(3L);
        visitor.setCreatedAt(LocalDateTime.of(2026, 6, 1, 8, 0));
        visitor.setUpdatedAt(LocalDateTime.of(2026, 6, 1, 8, 0));
        return visitor;
    }

    private static DormVisitorUpsertRequest createRequest(Long companyId) {
        DormVisitorUpsertRequest request = new DormVisitorUpsertRequest();
        request.setCompanyId(companyId);
        request.setResidentEmployeeId(5001L);
        request.setVisitorName("李访客");
        request.setVisitorMobile("13800000000");
        request.setVisitorOrg("访客单位");
        request.setRelationshipDesc("朋友");
        request.setBuildingId(10L);
        request.setRoomId(20L);
        request.setVisitReason("探访");
        request.setExpectedArrivalAt(LocalDateTime.of(2026, 6, 1, 9, 0));
        request.setRemark("备注");
        return request;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static AbstractWrapper<?, ?, ?> captureUpdateWrapper(DormVisitorMapper mapper) {
        ArgumentCaptor<Wrapper<DormVisitor>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    // ------------------------------------------------------------ 新建

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void create_success_generatesNumberValidatesAccommodationAndAudits() {
        String id = service.create(createRequest(1L), "k");

        assertEquals("1001", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(DormDailyConstants.NUMBER_VISITOR, null);

        ArgumentCaptor<DormVisitor> captor = ArgumentCaptor.forClass(DormVisitor.class);
        verify(visitorMapper).insert(captor.capture());
        DormVisitor saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-DV000001", saved.getVisitorRecordNo());
        assertEquals(5001L, saved.getResidentEmployeeId());
        assertEquals("李访客", saved.getVisitorName());
        assertEquals("13800000000", saved.getVisitorMobile());
        assertEquals("访客单位", saved.getVisitorOrg());
        assertEquals(10L, saved.getBuildingId());
        assertEquals(20L, saved.getRoomId());
        assertEquals(DormDailyConstants.VISITOR_STATUS_REGISTERED, saved.getStatus());
        assertEquals(2L, saved.getRecordedBy());
        assertNull(saved.getConfirmedBy());
        assertNull(saved.getConfirmedAt());
        assertNull(saved.getActualArrivalAt());
        assertNull(saved.getActualLeaveAt());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(DormDailyConstants.VISITOR_STATUS_REGISTERED),
                eq(DormDailyConstants.ACTION_CREATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_VISITOR_CREATE_REASON));
        ArgumentCaptor<String> fingerprintCaptor = ArgumentCaptor.forClass(String.class);
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_VISITOR), eq("k"),
                fingerprintCaptor.capture(), eq(1001L), eq(1L), eq(2L));
        assertNotNull(fingerprintCaptor.getValue());

        ArgumentCaptor<Wrapper<DormAllocation>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(allocationMapper).selectList(wrapperCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("employee_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(1L));
        assertTrue(params.contains(5001L));
        assertTrue(params.contains(DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN));
    }

    @Test
    void create_rejectsManualNumberInvalidFieldsAndActorMismatch() {
        DormVisitorUpsertRequest manual = createRequest(1L);
        manual.setVisitorRecordNo("GAD-DV999999");
        assertEquals("访客登记编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.create(manual, "k")).getMessage());

        DormVisitorUpsertRequest blankName = createRequest(1L);
        blankName.setVisitorName("  ");
        assertEquals("访客姓名不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        DormVisitorUpsertRequest missingEmployee = createRequest(1L);
        missingEmployee.setResidentEmployeeId(null);
        assertEquals("被访员工ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingEmployee, "k")).getMessage());

        DormVisitorUpsertRequest missingRoom = createRequest(1L);
        missingRoom.setRoomId(0L);
        assertEquals("房间ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingRoom, "k")).getMessage());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(createRequest(null), "k")).getMessage());

        DormVisitorUpsertRequest otherRecorder = createRequest(1L);
        otherRecorder.setRecordedBy(9L);
        assertEquals("登记人必须为当前操作人", assertThrows(ServiceException.class,
                () -> service.create(otherRecorder, "k")).getMessage());

        DormVisitorUpsertRequest zeroRecorder = createRequest(1L);
        zeroRecorder.setRecordedBy(0L);
        assertEquals("登记人格式不正确", assertThrows(ServiceException.class,
                () -> service.create(zeroRecorder, "k")).getMessage());

        verify(visitorMapper, never()).insert(any(DormVisitor.class));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_validatesBuildingAndRoomOwnership() {
        when(buildingMapper.selectById(10L)).thenReturn(null);
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(roomMapper.selectById(20L)).thenReturn(null);
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(roomMapper.selectById(20L)).thenReturn(room(20L, 2L, 10L));
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(roomMapper.selectById(20L)).thenReturn(room(20L, 1L, 30L));
        assertEquals("房间不属于所选楼栋", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        verify(visitorMapper, never()).insert(any(DormVisitor.class));
    }

    @Test
    void create_requiresCheckedInAllocationMatchingBuildingAndRoom() {
        when(allocationMapper.selectList(any())).thenReturn(List.of());
        assertEquals("被访员工当前无在住分配", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(allocationMapper.selectList(any())).thenReturn(null);
        assertEquals("被访员工当前无在住分配", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(allocationMapper.selectList(any())).thenReturn(List.of(allocation(1L, 1L, 10L, 21L)));
        assertEquals("被访员工当前住宿分配与所选楼栋/房间不一致", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(allocationMapper.selectList(any())).thenReturn(List.of(allocation(1L, 1L, 11L, 20L)));
        assertEquals("被访员工当前住宿分配与所选楼栋/房间不一致", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        verify(visitorMapper, never()).insert(any(DormVisitor.class));
    }

    @Test
    void create_explicitRecordedByEqualsOperator_isAccepted() {
        DormVisitorUpsertRequest request = createRequest(1L);
        request.setRecordedBy(2L);

        assertEquals("1001", service.create(request, "k"));
        ArgumentCaptor<DormVisitor> captor = ArgumentCaptor.forClass(DormVisitor.class);
        verify(visitorMapper).insert(captor.capture());
        assertEquals(2L, captor.getValue().getRecordedBy());
    }

    @Test
    void create_replaysIdempotentResultWithoutWriting() {
        when(idempotencyGuard.findReplayResult(eq(DormDailyConstants.BIZ_VISITOR), eq("k"), anyString()))
                .thenReturn(900L);

        assertEquals("900", service.create(createRequest(1L), "k"));
        verify(visitorMapper, never()).insert(any(DormVisitor.class));
        verify(allocationMapper, never()).selectList(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_updatesBaseFieldsOnlyWithCasAndAudit() {
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        DormVisitorUpsertRequest request = createRequest(1L);
        request.setVisitorName("新访客");
        request.setRecordedBy(3L);

        service.update(1001L, request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(visitorMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains("新访客"));
        assertTrue(params.contains("13800000000"));
        assertTrue(params.contains(1001L));
        assertTrue(params.contains(1L));
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_REGISTERED));

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_REGISTERED),
                eq(DormDailyConstants.VISITOR_STATUS_REGISTERED), eq(DormDailyConstants.ACTION_UPDATE),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_VISITOR), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    @Test
    void update_rejectsNonRegisteredIdentityChangeRecorderChangeAndStaleAccommodation() {
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CONFIRMED"));
        assertEquals("仅已登记(REGISTERED)状态的访客登记可修改", assertThrows(ServiceException.class,
                () -> service.update(1001L, createRequest(1L), "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "ARRIVED"));
        assertEquals("仅已登记(REGISTERED)状态的访客登记可修改", assertThrows(ServiceException.class,
                () -> service.update(1001L, createRequest(1L), "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        DormVisitorUpsertRequest changedRecorder = createRequest(1L);
        changedRecorder.setRecordedBy(9L);
        assertEquals("登记人不允许修改", assertThrows(ServiceException.class,
                () -> service.update(1001L, changedRecorder, "k")).getMessage());

        DormVisitorUpsertRequest changedEmployee = createRequest(1L);
        changedEmployee.setResidentEmployeeId(5002L);
        assertEquals("被访员工、楼栋、房间不允许修改", assertThrows(ServiceException.class,
                () -> service.update(1001L, changedEmployee, "k")).getMessage());

        DormVisitorUpsertRequest changedBuilding = createRequest(1L);
        changedBuilding.setBuildingId(11L);
        assertEquals("被访员工、楼栋、房间不允许修改", assertThrows(ServiceException.class,
                () -> service.update(1001L, changedBuilding, "k")).getMessage());

        DormVisitorUpsertRequest changedRoom = createRequest(1L);
        changedRoom.setRoomId(21L);
        assertEquals("被访员工、楼栋、房间不允许修改", assertThrows(ServiceException.class,
                () -> service.update(1001L, changedRoom, "k")).getMessage());

        when(allocationMapper.selectList(any())).thenReturn(List.of());
        assertEquals("被访员工当前无在住分配", assertThrows(ServiceException.class,
                () -> service.update(1001L, createRequest(1L), "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 2L, "REGISTERED"));
        assertEquals("宿舍访客登记不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(1001L, createRequest(1L), "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(null);
        assertEquals("宿舍访客登记不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(1001L, createRequest(1L), "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        when(allocationMapper.selectList(any())).thenReturn(List.of(allocation(1L, 1L, 10L, 20L)));
        DormVisitorUpsertRequest manual = createRequest(1L);
        manual.setVisitorRecordNo("GAD-DV000999");
        assertEquals("访客登记编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.update(1001L, manual, "k")).getMessage());

        verify(visitorMapper, never()).update(isNull(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void update_replayReturnsWithoutCasAndCasConflictRejectsWith409() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        service.update(1001L, createRequest(1L), "k");
        verify(visitorMapper, never()).update(isNull(), any());
        verify(visitorMapper, never()).selectById(any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        when(visitorMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(auditTrail, idempotencyGuard);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.update(1001L, createRequest(1L), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍访客登记已被他人修改或删除，请刷新后重试"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    // ------------------------------------------------------------ 确认

    @Test
    void confirm_successSetsConfirmerWithCasAuditAndDefaultReason() {
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        DormVisitorActionRequest request = new DormVisitorActionRequest();
        request.setReason("同意来访");

        service.confirm(1L, 1001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(visitorMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_CONFIRMED));
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_REGISTERED));
        assertTrue(params.contains(2L));
        assertTrue(params.contains(1001L));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_REGISTERED),
                eq(DormDailyConstants.VISITOR_STATUS_CONFIRMED), eq(DormDailyConstants.ACTION_CONFIRM),
                eq(operator), eq("同意来访"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_VISITOR), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        clearInvocations(visitorMapper, auditTrail);
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        service.confirm(1L, 1001L, null, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_REGISTERED),
                eq(DormDailyConstants.VISITOR_STATUS_CONFIRMED), eq(DormDailyConstants.ACTION_CONFIRM),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_CONFIRM_REASON));
    }

    @Test
    void confirm_enforcesSeparationOfDutiesAndStateRules() {
        DormVisitor recordedBySelf = visitor(1001L, 1L, "REGISTERED");
        recordedBySelf.setRecordedBy(2L);
        when(visitorMapper.selectById(1001L)).thenReturn(recordedBySelf);
        assertEquals("确认人不得为登记人", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, null, "k")).getMessage());

        DormVisitor residentSelf = visitor(1001L, 1L, "REGISTERED");
        residentSelf.setResidentEmployeeId(2L);
        when(visitorMapper.selectById(1001L)).thenReturn(residentSelf);
        assertEquals("确认人不得为被访员工", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, null, "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CONFIRMED"));
        assertEquals("访客登记已确认，不允许重复确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, null, "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "ARRIVED"));
        assertEquals("仅已登记(REGISTERED)状态的访客登记可确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, null, "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "LEFT"));
        assertEquals("仅已登记(REGISTERED)状态的访客登记可确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, null, "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 2L, "REGISTERED"));
        assertEquals("宿舍访客登记不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, null, "k")).getMessage());

        DormVisitorActionRequest mismatch = new DormVisitorActionRequest();
        mismatch.setCompanyId(2L);
        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, mismatch, "k")).getMessage());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.confirm(null, 1001L, null, "k")).getMessage());
        assertEquals("访客登记ID不能为空", assertThrows(ServiceException.class,
                () -> service.confirm(1L, null, null, "k")).getMessage());

        verify(visitorMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_replayReturnsWithoutCas() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        service.confirm(1L, 1001L, null, "k");
        verify(visitorMapper, never()).selectById(any());
        verify(visitorMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 拒绝 / 取消

    @Test
    void reject_allowsRegisteredAndConfirmedOnly() {
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        DormVisitorActionRequest request = new DormVisitorActionRequest();
        request.setReason("材料不全");
        service.reject(1L, 1001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(visitorMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_REJECTED));
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_REGISTERED));
        assertTrue(wrapper.getTargetSql().contains("status ="));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_REGISTERED),
                eq(DormDailyConstants.VISITOR_STATUS_REJECTED), eq(DormDailyConstants.ACTION_REJECT),
                eq(operator), eq("材料不全"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_VISITOR), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        clearInvocations(visitorMapper, auditTrail);
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CONFIRMED"));
        service.reject(1L, 1001L, null, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_CONFIRMED),
                eq(DormDailyConstants.VISITOR_STATUS_REJECTED), eq(DormDailyConstants.ACTION_REJECT),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_REJECT_REASON));

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REJECTED"));
        assertEquals("访客登记已拒绝，不允许重复拒绝", assertThrows(ServiceException.class,
                () -> service.reject(1L, 1001L, null, "k2")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "ARRIVED"));
        assertEquals("当前状态不允许拒绝访客登记", assertThrows(ServiceException.class,
                () -> service.reject(1L, 1001L, null, "k2")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "LEFT"));
        assertEquals("当前状态不允许拒绝访客登记", assertThrows(ServiceException.class,
                () -> service.reject(1L, 1001L, null, "k2")).getMessage());
    }

    @Test
    void cancel_allowsRegisteredAndConfirmedOnly() {
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CONFIRMED"));
        service.cancel(1L, 1001L, null, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(visitorMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_CANCELLED));
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_CONFIRMED));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_CONFIRMED),
                eq(DormDailyConstants.VISITOR_STATUS_CANCELLED), eq(DormDailyConstants.ACTION_CANCEL),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_CANCEL_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_VISITOR), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        clearInvocations(visitorMapper, auditTrail);
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        service.cancel(1L, 1001L, null, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_REGISTERED),
                eq(DormDailyConstants.VISITOR_STATUS_CANCELLED), eq(DormDailyConstants.ACTION_CANCEL),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_CANCEL_REASON));

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CANCELLED"));
        assertEquals("访客登记已取消，不允许重复取消", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, null, "k2")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "ARRIVED"));
        assertEquals("当前状态不允许取消访客登记", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, null, "k2")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "LEFT"));
        assertEquals("当前状态不允许取消访客登记", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, null, "k2")).getMessage());
    }

    // ------------------------------------------------------------ 到达 / 离开

    @Test
    void arrive_requiresConfirmedAndUsesProvidedOrDefaultTime() {
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        assertEquals("仅已确认(CONFIRMED)状态的访客登记可登记到达", assertThrows(ServiceException.class,
                () -> service.arrive(1L, 1001L, null, "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "ARRIVED"));
        assertEquals("访客已到达，不允许重复登记到达", assertThrows(ServiceException.class,
                () -> service.arrive(1L, 1001L, null, "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CONFIRMED"));
        LocalDateTime arrival = LocalDateTime.of(2026, 6, 1, 9, 30);
        DormVisitorArriveRequest request = new DormVisitorArriveRequest();
        request.setActualArrivalAt(arrival);
        service.arrive(1L, 1001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(visitorMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_ARRIVED));
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_CONFIRMED));
        assertTrue(params.contains(arrival));
        assertTrue(wrapper.getTargetSql().contains("status ="));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_CONFIRMED),
                eq(DormDailyConstants.VISITOR_STATUS_ARRIVED), eq(DormDailyConstants.ACTION_ARRIVE),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_ARRIVE_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_VISITOR), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        clearInvocations(visitorMapper, auditTrail);
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CONFIRMED"));
        service.arrive(1L, 1001L, null, "k2");
        AbstractWrapper<?, ?, ?> defaultWrapper = captureUpdateWrapper(visitorMapper);
        assertTrue(defaultWrapper.getParamNameValuePairs().values().stream()
                .anyMatch(value -> value instanceof LocalDateTime));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_CONFIRMED),
                eq(DormDailyConstants.VISITOR_STATUS_ARRIVED), eq(DormDailyConstants.ACTION_ARRIVE),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_ARRIVE_REASON));
    }

    @Test
    void leave_requiresArrivedAndRejectsLeaveBeforeArrival() {
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "CONFIRMED"));
        assertEquals("仅已到达(ARRIVED)状态的访客登记可登记离开", assertThrows(ServiceException.class,
                () -> service.leave(1L, 1001L, null, "k")).getMessage());

        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "LEFT"));
        assertEquals("访客已离开，不允许重复登记离开", assertThrows(ServiceException.class,
                () -> service.leave(1L, 1001L, null, "k")).getMessage());

        DormVisitor arrived = visitor(1001L, 1L, "ARRIVED");
        arrived.setActualArrivalAt(LocalDateTime.of(2026, 6, 1, 9, 0));
        when(visitorMapper.selectById(1001L)).thenReturn(arrived);
        DormVisitorLeaveRequest early = new DormVisitorLeaveRequest();
        early.setActualLeaveAt(LocalDateTime.of(2026, 6, 1, 8, 59, 59));
        assertEquals("实际离开时间不得早于实际到访时间", assertThrows(ServiceException.class,
                () -> service.leave(1L, 1001L, early, "k")).getMessage());

        LocalDateTime leaveAt = LocalDateTime.of(2026, 6, 1, 10, 30);
        DormVisitorLeaveRequest request = new DormVisitorLeaveRequest();
        request.setActualLeaveAt(leaveAt);
        service.leave(1L, 1001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(visitorMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_LEFT));
        assertTrue(params.contains(DormDailyConstants.VISITOR_STATUS_ARRIVED));
        assertTrue(params.contains(leaveAt));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_ARRIVED),
                eq(DormDailyConstants.VISITOR_STATUS_LEFT), eq(DormDailyConstants.ACTION_LEAVE),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_LEAVE_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_VISITOR), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        clearInvocations(visitorMapper, auditTrail);
        DormVisitor arrivedEarlier = visitor(1001L, 1L, "ARRIVED");
        arrivedEarlier.setActualArrivalAt(LocalDateTime.now().minusHours(1));
        when(visitorMapper.selectById(1001L)).thenReturn(arrivedEarlier);
        service.leave(1L, 1001L, null, "k2");
        AbstractWrapper<?, ?, ?> defaultWrapper = captureUpdateWrapper(visitorMapper);
        assertTrue(defaultWrapper.getParamNameValuePairs().values().stream()
                .anyMatch(value -> value instanceof LocalDateTime));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_VISITOR), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.VISITOR_STATUS_ARRIVED),
                eq(DormDailyConstants.VISITOR_STATUS_LEFT), eq(DormDailyConstants.ACTION_LEAVE),
                eq(operator), eq(DormDailyConstants.DEFAULT_VISITOR_LEAVE_REASON));
    }

    @Test
    void leave_atExactlyArrivalTime_isAllowed() {
        DormVisitor arrived = visitor(1001L, 1L, "ARRIVED");
        LocalDateTime arrival = LocalDateTime.of(2026, 6, 1, 9, 0);
        arrived.setActualArrivalAt(arrival);
        when(visitorMapper.selectById(1001L)).thenReturn(arrived);
        DormVisitorLeaveRequest request = new DormVisitorLeaveRequest();
        request.setActualLeaveAt(arrival);

        service.leave(1L, 1001L, request, "k");

        verify(visitorMapper).update(isNull(), any());
    }

    // ------------------------------------------------------------ 查询与详情

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void pageAndDetail_enforceCompanyIsolationValidationAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormVisitorQuery missingCompany = new DormVisitorQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());
        DormVisitorQuery badStatus = new DormVisitorQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("x");
        assertEquals("访客登记状态不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        DormVisitorQuery query = new DormVisitorQuery();
        query.setCompanyId(1L);
        query.setResidentEmployeeId(5001L);
        query.setBuildingId(10L);
        query.setRoomId(20L);
        query.setRecordedBy(3L);
        query.setStatus("confirmed");
        query.setKeyword(" 李 ");
        query.setExpectedArrivalFrom(LocalDateTime.of(2026, 6, 1, 0, 0));
        query.setExpectedArrivalTo(LocalDateTime.of(2026, 6, 2, 0, 0));
        query.setActualArrivalFrom(LocalDateTime.of(2026, 6, 1, 8, 0));
        query.setActualArrivalTo(LocalDateTime.of(2026, 6, 1, 20, 0));

        DormVisitor row = visitor(1001L, 1L, "CONFIRMED");
        row.setConfirmedBy(2L);
        row.setConfirmedAt(LocalDateTime.of(2026, 6, 1, 8, 30));
        row.setActualArrivalAt(LocalDateTime.of(2026, 6, 1, 9, 30));
        row.setActualLeaveAt(LocalDateTime.of(2026, 6, 1, 11, 0));
        Page<DormVisitor> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(visitorMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormVisitorVO vo = result.getRecords().get(0);
        assertEquals("1001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-DV000001", vo.getVisitorRecordNo());
        assertEquals("5001", vo.getResidentEmployeeId());
        assertEquals("李访客", vo.getVisitorName());
        assertEquals("13800000000", vo.getVisitorMobile());
        assertEquals("访客单位", vo.getVisitorOrg());
        assertEquals("朋友", vo.getRelationshipDesc());
        assertEquals("10", vo.getBuildingId());
        assertEquals("20", vo.getRoomId());
        assertEquals("探访", vo.getVisitReason());
        assertEquals("2026-06-01 09:30:00", vo.getActualArrivalAt());
        assertEquals("2026-06-01 11:00:00", vo.getActualLeaveAt());
        assertEquals("CONFIRMED", vo.getStatus());
        assertEquals("2", vo.getConfirmedBy());
        assertEquals("2026-06-01 08:30:00", vo.getConfirmedAt());
        assertEquals("3", vo.getRecordedBy());
        assertEquals("2026-06-01 08:00:00", vo.getCreatedAt());

        ArgumentCaptor<Wrapper<DormVisitor>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(visitorMapper).selectPage(any(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("resident_employee_id ="));
        assertTrue(sql.contains("building_id ="));
        assertTrue(sql.contains("room_id ="));
        assertTrue(sql.contains("recorded_by ="));
        assertTrue(sql.contains("status ="));
        assertTrue(sql.contains("expected_arrival_at >="));
        assertTrue(sql.contains("expected_arrival_at <="));
        assertTrue(sql.contains("actual_arrival_at >="));
        assertTrue(sql.contains("actual_arrival_at <="));
        assertTrue(sql.contains("LIKE"));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(1L));
        assertTrue(params.contains(5001L));
        assertTrue(params.contains(10L));
        assertTrue(params.contains(20L));
        assertTrue(params.contains(3L));
        assertTrue(params.contains("CONFIRMED"));
        assertTrue(params.stream().anyMatch(value -> value instanceof String && ((String) value).contains("李")));

        when(visitorMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        assertEquals("访客登记ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 1001L)).getMessage());
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 2L, "REGISTERED"));
        assertEquals("宿舍访客登记不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 1001L)).getMessage());
        when(visitorMapper.selectById(1001L)).thenReturn(null);
        assertEquals("宿舍访客登记不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 1001L)).getMessage());
        when(visitorMapper.selectById(1001L)).thenReturn(visitor(1001L, 1L, "REGISTERED"));
        DormVisitorVO detail = service.detail(1L, 1001L);
        assertEquals("1001", detail.getId());
        assertEquals("REGISTERED", detail.getStatus());
        assertEquals("3", detail.getRecordedBy());
        assertNull(detail.getConfirmedBy());
        assertEquals("2026-06-01 08:00:00", detail.getUpdatedAt());
    }
}
