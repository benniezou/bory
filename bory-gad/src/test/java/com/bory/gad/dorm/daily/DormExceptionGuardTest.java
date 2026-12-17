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
import com.bory.gad.dorm.daily.domain.DormException;
import com.bory.gad.dorm.daily.dto.DormExceptionActionRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionAssignRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionQuery;
import com.bory.gad.dorm.daily.dto.DormExceptionResolveRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionUpsertRequest;
import com.bory.gad.dorm.daily.mapper.DormExceptionMapper;
import com.bory.gad.dorm.daily.service.impl.DormExceptionServiceImpl;
import com.bory.gad.dorm.daily.service.impl.DormExceptionTxService;
import com.bory.gad.dorm.daily.vo.DormExceptionVO;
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
 * 宿舍业务异常记录守卫：发号 GAD_DORM_EXCEPTION 拒绝手工编号、异常类型/来源/严重程度枚举与默认 MEDIUM、
 * 发生时间必填、楼栋/房间可选但需同公司且房间属于楼栋、上报人必须为当前操作人；
 * 状态机 OPEN→(assign)PROCESSING（可重新指派）→(resolve 仅 PROCESSING)RESOLVED→(verify 复核人≠处理人)CLOSED；
 * 仅 OPEN/PROCESSING 可编辑且 PROCESSING 必须保留处理责任人、上报人不可变；公司隔离、CAS 与审计（GAD_DORM_EXCEPTION）。
 */
class DormExceptionGuardTest extends DormDailyGuardTestBase {

    private DormExceptionMapper exceptionMapper;

    private DormBuildingMapper buildingMapper;

    private DormRoomMapper roomMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormExceptionServiceImpl service;

    @BeforeEach
    void setUp() {
        exceptionMapper = mock(DormExceptionMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormExceptionTxService realTx = new DormExceptionTxService(exceptionMapper, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new DormExceptionServiceImpl(realTx, exceptionMapper, buildingMapper, roomMapper,
                idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormDailyConstants.NUMBER_EXCEPTION), isNull()))
                .thenReturn("GAD-DE000001");
        when(exceptionMapper.insert(any(DormException.class))).thenAnswer(invocation -> {
            DormException entity = invocation.getArgument(0);
            entity.setId(3001L);
            return 1;
        });
        when(exceptionMapper.update(isNull(), any())).thenReturn(1);
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(roomMapper.selectById(20L)).thenReturn(room(20L, 1L, 10L));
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

    private static DormException exception(long id, long companyId, String status) {
        DormException exception = new DormException();
        exception.setId(id);
        exception.setCompanyId(companyId);
        exception.setExceptionNo("GAD-DE000001");
        exception.setExceptionType("DAMAGE");
        exception.setSourceType("ROOM");
        exception.setSourceId(7001L);
        exception.setEmployeeId(5001L);
        exception.setBuildingId(10L);
        exception.setRoomId(20L);
        exception.setSeverity("MEDIUM");
        exception.setDescription("墙面破损");
        exception.setOccurredAt(LocalDateTime.of(2026, 6, 1, 10, 0));
        exception.setReportedBy(3L);
        exception.setStatus(status);
        exception.setCreatedAt(LocalDateTime.of(2026, 6, 1, 8, 0));
        exception.setUpdatedAt(LocalDateTime.of(2026, 6, 1, 8, 0));
        return exception;
    }

    private static DormExceptionUpsertRequest createRequest(Long companyId) {
        DormExceptionUpsertRequest request = new DormExceptionUpsertRequest();
        request.setCompanyId(companyId);
        request.setExceptionType("damage");
        request.setSourceType("room");
        request.setSourceId(7001L);
        request.setEmployeeId(5001L);
        request.setBuildingId(10L);
        request.setRoomId(20L);
        request.setDescription("墙面破损");
        request.setOccurredAt(LocalDateTime.of(2026, 6, 1, 10, 0));
        request.setAssignedTo(4001L);
        return request;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static AbstractWrapper<?, ?, ?> captureUpdateWrapper(DormExceptionMapper mapper) {
        ArgumentCaptor<Wrapper<DormException>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_success_defaultsSeverityMediumNormalizesEnumsAndAudits() {
        String id = service.create(createRequest(1L), "k");

        assertEquals("3001", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(DormDailyConstants.NUMBER_EXCEPTION, null);
        verify(buildingMapper).selectById(10L);
        verify(roomMapper).selectById(20L);

        ArgumentCaptor<DormException> captor = ArgumentCaptor.forClass(DormException.class);
        verify(exceptionMapper).insert(captor.capture());
        DormException saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-DE000001", saved.getExceptionNo());
        assertEquals(DormDailyConstants.EXCEPTION_TYPE_DAMAGE, saved.getExceptionType());
        assertEquals(DormDailyConstants.SOURCE_ROOM, saved.getSourceType());
        assertEquals(7001L, saved.getSourceId());
        assertEquals(5001L, saved.getEmployeeId());
        assertEquals(10L, saved.getBuildingId());
        assertEquals(20L, saved.getRoomId());
        assertEquals(DormDailyConstants.SEVERITY_MEDIUM, saved.getSeverity());
        assertEquals("墙面破损", saved.getDescription());
        assertEquals(LocalDateTime.of(2026, 6, 1, 10, 0), saved.getOccurredAt());
        assertEquals(2L, saved.getReportedBy());
        assertEquals(4001L, saved.getAssignedTo());
        assertEquals(DormDailyConstants.EXCEPTION_STATUS_OPEN, saved.getStatus());
        assertNull(saved.getResolvedBy());
        assertNull(saved.getResolvedAt());
        assertNull(saved.getVerifiedBy());
        assertNull(saved.getVerifiedAt());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(DormDailyConstants.EXCEPTION_STATUS_OPEN),
                eq(DormDailyConstants.ACTION_CREATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_EXCEPTION_CREATE_REASON));
        ArgumentCaptor<String> fingerprintCaptor = ArgumentCaptor.forClass(String.class);
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_EXCEPTION), eq("k"),
                fingerprintCaptor.capture(), eq(3001L), eq(1L), eq(2L));
        assertNotNull(fingerprintCaptor.getValue());
    }

    @Test
    void create_success_allowsOptionalSourceTypeLocationAndExplicitSeverity() {
        DormExceptionUpsertRequest request = createRequest(1L);
        request.setSourceType(null);
        request.setSourceId(null);
        request.setEmployeeId(null);
        request.setBuildingId(null);
        request.setRoomId(null);
        request.setAssignedTo(null);
        request.setSeverity("high");
        request.setReportedBy(2L);

        assertEquals("3001", service.create(request, "k"));

        ArgumentCaptor<DormException> captor = ArgumentCaptor.forClass(DormException.class);
        verify(exceptionMapper).insert(captor.capture());
        DormException saved = captor.getValue();
        assertNull(saved.getSourceType());
        assertNull(saved.getSourceId());
        assertNull(saved.getEmployeeId());
        assertNull(saved.getBuildingId());
        assertNull(saved.getRoomId());
        assertNull(saved.getAssignedTo());
        assertEquals(DormDailyConstants.SEVERITY_HIGH, saved.getSeverity());
        assertEquals(2L, saved.getReportedBy());
        assertEquals(DormDailyConstants.EXCEPTION_STATUS_OPEN, saved.getStatus());

        verify(buildingMapper, never()).selectById(any());
        verify(roomMapper, never()).selectById(any());
    }

    @Test
    void create_rejectsManualNumberInvalidEnumsFieldsAndActorMismatch() {
        DormExceptionUpsertRequest manual = createRequest(1L);
        manual.setExceptionNo("GAD-DE999999");
        assertEquals("异常记录编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.create(manual, "k")).getMessage());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(createRequest(null), "k")).getMessage());

        DormExceptionUpsertRequest missingType = createRequest(1L);
        missingType.setExceptionType(" ");
        assertEquals("异常类型不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingType, "k")).getMessage());

        DormExceptionUpsertRequest badType = createRequest(1L);
        badType.setExceptionType("x");
        assertEquals("异常类型不正确：X", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        DormExceptionUpsertRequest badSource = createRequest(1L);
        badSource.setSourceType("x");
        assertEquals("来源类型不正确：X", assertThrows(ServiceException.class,
                () -> service.create(badSource, "k")).getMessage());

        DormExceptionUpsertRequest badSeverity = createRequest(1L);
        badSeverity.setSeverity("x");
        assertEquals("严重程度不正确：X", assertThrows(ServiceException.class,
                () -> service.create(badSeverity, "k")).getMessage());

        DormExceptionUpsertRequest blankDescription = createRequest(1L);
        blankDescription.setDescription("  ");
        assertEquals("异常描述不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankDescription, "k")).getMessage());

        DormExceptionUpsertRequest missingOccurred = createRequest(1L);
        missingOccurred.setOccurredAt(null);
        assertEquals("发生时间不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingOccurred, "k")).getMessage());

        DormExceptionUpsertRequest badSourceId = createRequest(1L);
        badSourceId.setSourceId(0L);
        assertEquals("来源单据ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badSourceId, "k")).getMessage());

        DormExceptionUpsertRequest badEmployee = createRequest(1L);
        badEmployee.setEmployeeId(-1L);
        assertEquals("员工ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badEmployee, "k")).getMessage());

        DormExceptionUpsertRequest badBuilding = createRequest(1L);
        badBuilding.setBuildingId(0L);
        assertEquals("楼栋ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badBuilding, "k")).getMessage());

        DormExceptionUpsertRequest badRoom = createRequest(1L);
        badRoom.setRoomId(0L);
        assertEquals("房间ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badRoom, "k")).getMessage());

        DormExceptionUpsertRequest badAssignee = createRequest(1L);
        badAssignee.setAssignedTo(0L);
        assertEquals("处理责任人格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badAssignee, "k")).getMessage());

        DormExceptionUpsertRequest otherReporter = createRequest(1L);
        otherReporter.setReportedBy(9L);
        assertEquals("上报人必须为当前操作人", assertThrows(ServiceException.class,
                () -> service.create(otherReporter, "k")).getMessage());

        DormExceptionUpsertRequest zeroReporter = createRequest(1L);
        zeroReporter.setReportedBy(0L);
        assertEquals("上报人格式不正确", assertThrows(ServiceException.class,
                () -> service.create(zeroReporter, "k")).getMessage());

        verify(exceptionMapper, never()).insert(any(DormException.class));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_validatesOptionalBuildingAndRoomOwnership() {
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

        DormExceptionUpsertRequest roomOnly = createRequest(1L);
        roomOnly.setBuildingId(null);
        when(roomMapper.selectById(20L)).thenReturn(room(20L, 2L, 10L));
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(roomOnly, "k")).getMessage());

        verify(exceptionMapper, never()).insert(any(DormException.class));
    }

    @Test
    void create_replaysIdempotentResultWithoutWriting() {
        when(idempotencyGuard.findReplayResult(eq(DormDailyConstants.BIZ_EXCEPTION), eq("k"), anyString()))
                .thenReturn(3999L);

        assertEquals("3999", service.create(createRequest(1L), "k"));
        verify(exceptionMapper, never()).insert(any(DormException.class));
        verify(buildingMapper, never()).selectById(any());
        verify(roomMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_allowsOpenAndProcessingWithCasAndAudit() {
        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        DormExceptionUpsertRequest request = createRequest(1L);
        request.setExceptionType("safety");
        request.setSeverity("critical");
        request.setDescription("更新描述");
        request.setAssignedTo(4002L);
        request.setReportedBy(3L);
        request.setReason("补充说明");

        service.update(3001L, request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(exceptionMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_TYPE_SAFETY));
        assertTrue(params.contains(DormDailyConstants.SEVERITY_CRITICAL));
        assertTrue(params.contains("更新描述"));
        assertTrue(params.contains(3001L));
        assertTrue(params.contains(1L));
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_STATUS_OPEN));
        assertTrue(params.contains(4002L));

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_OPEN),
                eq(DormDailyConstants.EXCEPTION_STATUS_OPEN), eq(DormDailyConstants.ACTION_UPDATE),
                eq(operator), eq("补充说明"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_EXCEPTION), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));

        clearInvocations(exceptionMapper, auditTrail);
        DormException processing = exception(3001L, 1L, "PROCESSING");
        processing.setAssignedTo(4001L);
        when(exceptionMapper.selectById(3001L)).thenReturn(processing);
        DormExceptionUpsertRequest reassign = createRequest(1L);
        reassign.setAssignedTo(4002L);
        service.update(3001L, reassign, "k2");
        AbstractWrapper<?, ?, ?> second = captureUpdateWrapper(exceptionMapper);
        var secondParams = second.getParamNameValuePairs().values();
        assertTrue(secondParams.contains(DormDailyConstants.EXCEPTION_STATUS_PROCESSING));
        assertTrue(secondParams.contains(4002L));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_PROCESSING),
                eq(DormDailyConstants.EXCEPTION_STATUS_PROCESSING), eq(DormDailyConstants.ACTION_UPDATE),
                eq(operator), eq(DormDailyConstants.DEFAULT_EXCEPTION_UPDATE_REASON));
    }

    @Test
    void update_rejectsNonEditableReporterChangeProcessingWithoutAssigneeAndForeignLocation() {
        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "RESOLVED"));
        assertEquals("仅待处理(OPEN)或处理中(PROCESSING)状态的异常记录可修改", assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "CLOSED"));
        assertEquals("仅待处理(OPEN)或处理中(PROCESSING)状态的异常记录可修改", assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        DormExceptionUpsertRequest changedReporter = createRequest(1L);
        changedReporter.setReportedBy(2L);
        assertEquals("上报人不允许修改", assertThrows(ServiceException.class,
                () -> service.update(3001L, changedReporter, "k")).getMessage());

        DormException processing = exception(3001L, 1L, "PROCESSING");
        processing.setAssignedTo(4001L);
        when(exceptionMapper.selectById(3001L)).thenReturn(processing);
        DormExceptionUpsertRequest clearAssignee = createRequest(1L);
        clearAssignee.setAssignedTo(null);
        assertEquals("处理中(PROCESSING)的异常记录必须保留处理责任人", assertThrows(ServiceException.class,
                () -> service.update(3001L, clearAssignee, "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k")).getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(roomMapper.selectById(20L)).thenReturn(room(20L, 2L, 10L));
        assertEquals("房间不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k")).getMessage());

        when(roomMapper.selectById(20L)).thenReturn(room(20L, 1L, 30L));
        assertEquals("房间不属于所选楼栋", assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 2L, "OPEN"));
        assertEquals("宿舍业务异常记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(null);
        assertEquals("宿舍业务异常记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k")).getMessage());

        DormExceptionUpsertRequest manual = createRequest(1L);
        manual.setExceptionNo("GAD-DE000999");
        assertEquals("异常记录编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.update(3001L, manual, "k")).getMessage());

        verify(exceptionMapper, never()).update(isNull(), any());
    }

    @Test
    void update_replayAndCasConflict() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(3001L);
        service.update(3001L, createRequest(1L), "k");
        verify(exceptionMapper, never()).selectById(any());
        verify(exceptionMapper, never()).update(isNull(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        when(exceptionMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(auditTrail, idempotencyGuard);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.update(3001L, createRequest(1L), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍业务异常记录已被他人修改或删除，请刷新后重试"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    // ------------------------------------------------------------ 指派

    @Test
    void assign_openToProcessingAndAllowsProcessingReassign() {
        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        DormExceptionAssignRequest request = new DormExceptionAssignRequest();
        request.setAssignedTo(4001L);
        request.setReason("指派维修");

        service.assign(1L, 3001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(exceptionMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_STATUS_PROCESSING));
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_STATUS_OPEN));
        assertTrue(params.contains(4001L));
        assertTrue(params.contains(3001L));
        assertTrue(params.contains(1L));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_OPEN),
                eq(DormDailyConstants.EXCEPTION_STATUS_PROCESSING), eq(DormDailyConstants.ACTION_ASSIGN),
                eq(operator), eq("指派维修"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_EXCEPTION), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));

        clearInvocations(exceptionMapper, auditTrail);
        DormException processing = exception(3001L, 1L, "PROCESSING");
        processing.setAssignedTo(4001L);
        when(exceptionMapper.selectById(3001L)).thenReturn(processing);
        DormExceptionAssignRequest reassign = new DormExceptionAssignRequest();
        reassign.setAssignedTo(4002L);
        service.assign(1L, 3001L, reassign, "k2");
        AbstractWrapper<?, ?, ?> second = captureUpdateWrapper(exceptionMapper);
        var secondParams = second.getParamNameValuePairs().values();
        assertTrue(secondParams.contains(DormDailyConstants.EXCEPTION_STATUS_PROCESSING));
        assertTrue(secondParams.contains(4002L));
        assertTrue(secondParams.contains(3001L));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_PROCESSING),
                eq(DormDailyConstants.EXCEPTION_STATUS_PROCESSING), eq(DormDailyConstants.ACTION_ASSIGN),
                eq(operator), eq(DormDailyConstants.DEFAULT_EXCEPTION_ASSIGN_REASON));
    }

    @Test
    void assign_rejectsMissingAssigneeTerminalStatesAndForeignCompany() {
        DormExceptionAssignRequest missing = new DormExceptionAssignRequest();
        assertEquals("处理责任人不能为空", assertThrows(ServiceException.class,
                () -> service.assign(1L, 3001L, missing, "k")).getMessage());

        DormExceptionAssignRequest zero = new DormExceptionAssignRequest();
        zero.setAssignedTo(0L);
        assertEquals("处理责任人不能为空", assertThrows(ServiceException.class,
                () -> service.assign(1L, 3001L, zero, "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "RESOLVED"));
        assertEquals("已解决(RESOLVED)的异常记录不允许指派", assertThrows(ServiceException.class,
                () -> service.assign(1L, 3001L, validAssign(4001L), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "CLOSED"));
        assertEquals("已关闭(CLOSED)的异常记录不允许指派", assertThrows(ServiceException.class,
                () -> service.assign(1L, 3001L, validAssign(4001L), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 2L, "OPEN"));
        assertEquals("宿舍业务异常记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.assign(1L, 3001L, validAssign(4001L), "k")).getMessage());

        DormExceptionAssignRequest mismatch = validAssign(4001L);
        mismatch.setCompanyId(2L);
        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.assign(1L, 3001L, mismatch, "k")).getMessage());

        verify(exceptionMapper, never()).update(isNull(), any());
    }

    private static DormExceptionAssignRequest validAssign(long assignedTo) {
        DormExceptionAssignRequest request = new DormExceptionAssignRequest();
        request.setAssignedTo(assignedTo);
        return request;
    }

    // ------------------------------------------------------------ 解决

    @Test
    void resolve_onlyProcessingRequiresResolutionAndAudits() {
        assertEquals("解决说明不能为空", assertThrows(ServiceException.class,
                () -> service.resolve(1L, 3001L, null, "k")).getMessage());

        DormExceptionResolveRequest blank = new DormExceptionResolveRequest();
        blank.setResolution("  ");
        assertEquals("解决说明不能为空", assertThrows(ServiceException.class,
                () -> service.resolve(1L, 3001L, blank, "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        assertEquals("仅处理中(PROCESSING)状态的异常记录可解决", assertThrows(ServiceException.class,
                () -> service.resolve(1L, 3001L, resolveRequest("已修复", null), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "RESOLVED"));
        assertEquals("异常记录已解决，不允许重复解决", assertThrows(ServiceException.class,
                () -> service.resolve(1L, 3001L, resolveRequest("已修复", null), "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "CLOSED"));
        assertEquals("仅处理中(PROCESSING)状态的异常记录可解决", assertThrows(ServiceException.class,
                () -> service.resolve(1L, 3001L, resolveRequest("已修复", null), "k")).getMessage());

        DormException processing = exception(3001L, 1L, "PROCESSING");
        processing.setAssignedTo(4001L);
        when(exceptionMapper.selectById(3001L)).thenReturn(processing);
        service.resolve(1L, 3001L, resolveRequest("已更换墙面", "处理完成"), "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(exceptionMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_STATUS_RESOLVED));
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_STATUS_PROCESSING));
        assertTrue(params.contains("已更换墙面"));
        assertTrue(params.contains(2L));
        assertTrue(params.contains(3001L));
        assertTrue(params.contains(1L));
        assertTrue(params.stream().anyMatch(value -> value instanceof LocalDateTime));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_PROCESSING),
                eq(DormDailyConstants.EXCEPTION_STATUS_RESOLVED), eq(DormDailyConstants.ACTION_RESOLVE),
                eq(operator), eq("处理完成"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_EXCEPTION), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));

        clearInvocations(exceptionMapper, auditTrail);
        when(exceptionMapper.selectById(3001L)).thenReturn(processing);
        service.resolve(1L, 3001L, resolveRequest("再次解决", null), "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_PROCESSING),
                eq(DormDailyConstants.EXCEPTION_STATUS_RESOLVED), eq(DormDailyConstants.ACTION_RESOLVE),
                eq(operator), eq(DormDailyConstants.DEFAULT_EXCEPTION_RESOLVE_REASON));
    }

    private static DormExceptionResolveRequest resolveRequest(String resolution, String reason) {
        DormExceptionResolveRequest request = new DormExceptionResolveRequest();
        request.setResolution(resolution);
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 复核关闭

    @Test
    void verify_onlyResolvedAndVerifierMustDifferFromResolver() {
        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        assertEquals("仅已解决(RESOLVED)状态的异常记录可复核关闭", assertThrows(ServiceException.class,
                () -> service.verify(1L, 3001L, null, "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "PROCESSING"));
        assertEquals("仅已解决(RESOLVED)状态的异常记录可复核关闭", assertThrows(ServiceException.class,
                () -> service.verify(1L, 3001L, null, "k")).getMessage());

        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "CLOSED"));
        assertEquals("异常记录已关闭，不允许重复关闭", assertThrows(ServiceException.class,
                () -> service.verify(1L, 3001L, null, "k")).getMessage());

        DormException resolvedBySelf = exception(3001L, 1L, "RESOLVED");
        resolvedBySelf.setResolvedBy(2L);
        when(exceptionMapper.selectById(3001L)).thenReturn(resolvedBySelf);
        assertEquals("复核人不得为处理人", assertThrows(ServiceException.class,
                () -> service.verify(1L, 3001L, null, "k")).getMessage());

        DormException resolved = exception(3001L, 1L, "RESOLVED");
        resolved.setResolvedBy(4L);
        resolved.setResolution("已更换墙面");
        when(exceptionMapper.selectById(3001L)).thenReturn(resolved);
        DormExceptionActionRequest request = new DormExceptionActionRequest();
        request.setReason("复核通过");
        service.verify(1L, 3001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(exceptionMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_STATUS_CLOSED));
        assertTrue(params.contains(DormDailyConstants.EXCEPTION_STATUS_RESOLVED));
        assertTrue(params.contains(2L));
        assertTrue(params.contains(3001L));
        assertTrue(params.contains(1L));
        assertTrue(params.stream().anyMatch(value -> value instanceof LocalDateTime));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_RESOLVED),
                eq(DormDailyConstants.EXCEPTION_STATUS_CLOSED), eq(DormDailyConstants.ACTION_VERIFY),
                eq(operator), eq("复核通过"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_EXCEPTION), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));

        clearInvocations(exceptionMapper, auditTrail);
        when(exceptionMapper.selectById(3001L)).thenReturn(resolved);
        service.verify(1L, 3001L, null, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_EXCEPTION), eq(3001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.EXCEPTION_STATUS_RESOLVED),
                eq(DormDailyConstants.EXCEPTION_STATUS_CLOSED), eq(DormDailyConstants.ACTION_VERIFY),
                eq(operator), eq(DormDailyConstants.DEFAULT_EXCEPTION_VERIFY_REASON));
    }

    @Test
    void resolveAndVerify_replayReturnsWithoutCas() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(3001L);
        service.resolve(1L, 3001L, resolveRequest("已修复", null), "k");
        service.verify(1L, 3001L, null, "k");
        verify(exceptionMapper, never()).selectById(any());
        verify(exceptionMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 查询与详情

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void pageAndDetail_enforceCompanyIsolationValidationAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormExceptionQuery missingCompany = new DormExceptionQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());

        DormExceptionQuery badType = new DormExceptionQuery();
        badType.setCompanyId(1L);
        badType.setExceptionType("x");
        assertEquals("异常类型不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badType)).getMessage());

        DormExceptionQuery badSource = new DormExceptionQuery();
        badSource.setCompanyId(1L);
        badSource.setSourceType("x");
        assertEquals("来源类型不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badSource)).getMessage());

        DormExceptionQuery badSeverity = new DormExceptionQuery();
        badSeverity.setCompanyId(1L);
        badSeverity.setSeverity("x");
        assertEquals("严重程度不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badSeverity)).getMessage());

        DormExceptionQuery badStatus = new DormExceptionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("x");
        assertEquals("异常状态不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        DormExceptionQuery query = new DormExceptionQuery();
        query.setCompanyId(1L);
        query.setSourceId(7001L);
        query.setEmployeeId(5001L);
        query.setBuildingId(10L);
        query.setRoomId(20L);
        query.setAssignedTo(4001L);
        query.setExceptionType("damage");
        query.setSourceType("room");
        query.setSeverity("high");
        query.setStatus("processing");
        query.setKeyword(" 破损 ");
        query.setOccurredFrom(LocalDateTime.of(2026, 6, 1, 0, 0));
        query.setOccurredTo(LocalDateTime.of(2026, 6, 2, 0, 0));

        DormException row = exception(3001L, 1L, "PROCESSING");
        row.setAssignedTo(4001L);
        row.setResolution("已修复");
        row.setResolvedBy(4L);
        row.setResolvedAt(LocalDateTime.of(2026, 6, 1, 11, 0));
        row.setVerifiedBy(5L);
        row.setVerifiedAt(LocalDateTime.of(2026, 6, 1, 12, 0));
        Page<DormException> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(exceptionMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormExceptionVO vo = result.getRecords().get(0);
        assertEquals("3001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-DE000001", vo.getExceptionNo());
        assertEquals("DAMAGE", vo.getExceptionType());
        assertEquals("ROOM", vo.getSourceType());
        assertEquals("7001", vo.getSourceId());
        assertEquals("5001", vo.getEmployeeId());
        assertEquals("10", vo.getBuildingId());
        assertEquals("20", vo.getRoomId());
        assertEquals("MEDIUM", vo.getSeverity());
        assertEquals("墙面破损", vo.getDescription());
        assertEquals("2026-06-01 10:00:00", vo.getOccurredAt());
        assertEquals("3", vo.getReportedBy());
        assertEquals("4001", vo.getAssignedTo());
        assertEquals("PROCESSING", vo.getStatus());
        assertEquals("已修复", vo.getResolution());
        assertEquals("4", vo.getResolvedBy());
        assertEquals("2026-06-01 11:00:00", vo.getResolvedAt());
        assertEquals("5", vo.getVerifiedBy());
        assertEquals("2026-06-01 12:00:00", vo.getVerifiedAt());
        assertEquals("2026-06-01 08:00:00", vo.getCreatedAt());

        ArgumentCaptor<Wrapper<DormException>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(exceptionMapper).selectPage(any(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("source_id ="));
        assertTrue(sql.contains("employee_id ="));
        assertTrue(sql.contains("building_id ="));
        assertTrue(sql.contains("room_id ="));
        assertTrue(sql.contains("assigned_to ="));
        assertTrue(sql.contains("exception_type ="));
        assertTrue(sql.contains("source_type ="));
        assertTrue(sql.contains("severity ="));
        assertTrue(sql.contains("status ="));
        assertTrue(sql.contains("occurred_at >="));
        assertTrue(sql.contains("occurred_at <="));
        assertTrue(sql.contains("LIKE"));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(1L));
        assertTrue(params.contains(7001L));
        assertTrue(params.contains(5001L));
        assertTrue(params.contains(10L));
        assertTrue(params.contains(20L));
        assertTrue(params.contains(4001L));
        assertTrue(params.contains("DAMAGE"));
        assertTrue(params.contains("ROOM"));
        assertTrue(params.contains("HIGH"));
        assertTrue(params.contains("PROCESSING"));
        assertTrue(params.stream().anyMatch(value -> value instanceof String && ((String) value).contains("破损")));

        when(exceptionMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        assertEquals("异常记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 3001L)).getMessage());
        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 2L, "OPEN"));
        assertEquals("宿舍业务异常记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 3001L)).getMessage());
        when(exceptionMapper.selectById(3001L)).thenReturn(null);
        assertEquals("宿舍业务异常记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 3001L)).getMessage());
        when(exceptionMapper.selectById(3001L)).thenReturn(exception(3001L, 1L, "OPEN"));
        DormExceptionVO detail = service.detail(1L, 3001L);
        assertEquals("3001", detail.getId());
        assertEquals("OPEN", detail.getStatus());
        assertEquals("MEDIUM", detail.getSeverity());
        assertNull(detail.getAssignedTo());
        assertNull(detail.getResolution());
        assertNull(detail.getResolvedBy());
    }
}
