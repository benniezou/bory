package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomResource;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomResourceMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomResourceServiceImpl;
import com.bory.gad.meeting.room.service.impl.MeetingRoomResourceTxService;
import com.bory.gad.meeting.room.vo.MeetingRoomResourceVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室关联办公资源编排守卫：resource_role 枚举、数量正数（缺省 1）、生效区间有序、
 * 同会议室同资源唯一、经会议室归属做公司隔离、所属会议室/资源不可变、启停同状态拦截。
 */
class MeetingRoomResourceGuardTest extends MeetingRoomGuardTestBase {

    private MeetingRoomResourceTxService txService;

    private MeetingRoomResourceMapper resourceMapper;

    private MeetingRoomMapper roomMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomResourceServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomResourceTxService.class);
        resourceMapper = mock(MeetingRoomResourceMapper.class);
        roomMapper = mock(MeetingRoomMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomResourceServiceImpl(txService, resourceMapper, roomMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private MeetingRoom room(long id, long companyId) {
        MeetingRoom room = new MeetingRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomCode("GAD-MR-000001");
        room.setRoomName("一号会议室");
        room.setRoomStatus(MeetingRoomConstants.ROOM_STATUS_AVAILABLE);
        room.setOpenStatus(MeetingRoomConstants.OPEN_STATUS_OPEN);
        return room;
    }

    private MeetingRoomResource resource(long id, long companyId, long roomId, long resourceId,
                                         String role, BigDecimal quantity, String status) {
        MeetingRoomResource resource = new MeetingRoomResource();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setRoomId(roomId);
        resource.setResourceId(resourceId);
        resource.setResourceRole(role);
        resource.setQuantity(quantity);
        resource.setIsRequired(0);
        resource.setIsPermanent(1);
        resource.setValidFrom(LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        resource.setValidTo(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        resource.setStatus(status);
        resource.setRemark("原备注");
        resource.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        return resource;
    }

    private MeetingRoomResourceUpsertRequest createRequest(long companyId, long roomId, long resourceId) {
        MeetingRoomResourceUpsertRequest request = new MeetingRoomResourceUpsertRequest();
        request.setCompanyId(companyId);
        request.setRoomId(roomId);
        request.setResourceId(resourceId);
        request.setResourceRole("projector");
        request.setIsRequired(1);
        request.setValidFrom(LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        request.setValidTo(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        request.setRemark(" 吊装投影 ");
        return request;
    }

    private MeetingRoomConfigStatusRequest statusRequest(String target, String reason) {
        MeetingRoomConfigStatusRequest request = new MeetingRoomConfigStatusRequest();
        request.setTargetStatus(target);
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_appliesDefaultsAndDelegates() {
        MeetingRoom room = room(10L, 1L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(resourceMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomResource.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(500L);

        String result = service.create(createRequest(1L, 10L, 30L), "k");

        assertEquals("500", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomResource> captor = ArgumentCaptor.forClass(MeetingRoomResource.class);
        verify(txService).create(captor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomResource saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getRoomId());
        assertEquals(30L, saved.getResourceId());
        assertEquals("PROJECTOR", saved.getResourceRole());
        assertEquals(BigDecimal.ONE, saved.getQuantity());
        assertEquals(1, saved.getIsRequired());
        assertEquals(1, saved.getIsPermanent());
        assertEquals("吊装投影", saved.getRemark());
        assertEquals(MeetingRoomConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0, 0), saved.getValidFrom());
    }

    @Test
    void create_rejectsInvalidRoleQuantityFlagsAndValidRange() {
        MeetingRoomResourceUpsertRequest badRole = createRequest(1L, 10L, 30L);
        badRole.setResourceRole("LAMP");
        ServiceException roleEx = assertThrows(ServiceException.class, () -> service.create(badRole, "k"));
        assertTrue(roleEx.getMessage().contains("资源角色不正确：LAMP"));

        MeetingRoomResourceUpsertRequest zeroQty = createRequest(1L, 10L, 30L);
        zeroQty.setQuantity(BigDecimal.ZERO);
        ServiceException zeroEx = assertThrows(ServiceException.class, () -> service.create(zeroQty, "k"));
        assertTrue(zeroEx.getMessage().contains("配置数量必须大于 0"));

        MeetingRoomResourceUpsertRequest negativeQty = createRequest(1L, 10L, 30L);
        negativeQty.setQuantity(new BigDecimal("-2"));
        ServiceException negativeEx = assertThrows(ServiceException.class,
                () -> service.create(negativeQty, "k"));
        assertTrue(negativeEx.getMessage().contains("配置数量必须大于 0"));

        MeetingRoomResourceUpsertRequest badRange = createRequest(1L, 10L, 30L);
        badRange.setValidFrom(LocalDateTime.of(2026, 2, 1, 0, 0, 0));
        badRange.setValidTo(LocalDateTime.of(2026, 1, 1, 0, 0, 0));
        ServiceException rangeEx = assertThrows(ServiceException.class, () -> service.create(badRange, "k"));
        assertTrue(rangeEx.getMessage().contains("配置生效时间不能晚于失效时间"));

        MeetingRoomResourceUpsertRequest badFlag = createRequest(1L, 10L, 30L);
        badFlag.setIsRequired(3);
        ServiceException flagEx = assertThrows(ServiceException.class, () -> service.create(badFlag, "k"));
        assertTrue(flagEx.getMessage().contains("是否必需资源只能为 0 或 1"));

        verify(roomMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsDuplicateForeignRoomNonWritableAndReplays() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(resourceMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, 10L, 30L), "k"));
        assertTrue(duplicate.getMessage().contains("会议室办公资源关联已存在"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        ServiceException foreign = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, 10L, 30L), "k"));
        assertTrue(foreign.getMessage().contains("会议室不存在或无权访问"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        doThrow(new ServiceException("无权写入该公司数据"))
                .when(companyScopeResolver).assertWritable(2L, 1L);
        ServiceException nonWritable = assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L, 10L, 30L), "k"));
        assertTrue(nonWritable.getMessage().contains("无权写入该公司数据"));

        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(500L);
        String replayed = service.create(createRequest(1L, 10L, 30L), "k");
        assertEquals("500", replayed);
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_delegatesPatchWithImmutableRoomAndResource() {
        MeetingRoomResource current = resource(40L, 1L, 10L, 30L, "PROJECTOR", BigDecimal.ONE,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(resourceMapper.selectById(40L)).thenReturn(current);
        MeetingRoomResourceUpsertRequest request = createRequest(1L, 10L, 30L);
        request.setId(40L);
        request.setResourceRole("display");
        request.setQuantity(new BigDecimal("2"));
        request.setIsRequired(0);
        request.setIsPermanent(0);
        request.setValidTo(LocalDateTime.of(2027, 1, 1, 0, 0, 0));
        request.setRemark(" 更新备注 ");

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomResource> patchCaptor = ArgumentCaptor.forClass(MeetingRoomResource.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        MeetingRoomResource patch = patchCaptor.getValue();
        assertEquals("DISPLAY", patch.getResourceRole());
        assertEquals(new BigDecimal("2"), patch.getQuantity());
        assertEquals(0, patch.getIsRequired());
        assertEquals(0, patch.getIsPermanent());
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0, 0), patch.getValidTo());
        assertEquals("更新备注", patch.getRemark());
    }

    @Test
    void update_rejectsRoomOrResourceChangeForeignAndReplays() {
        MeetingRoomResource current = resource(40L, 1L, 10L, 30L, "PROJECTOR", BigDecimal.ONE,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(resourceMapper.selectById(40L)).thenReturn(current);
        MeetingRoomResourceUpsertRequest roomChange = createRequest(1L, 11L, 30L);
        roomChange.setId(40L);
        ServiceException roomEx = assertThrows(ServiceException.class, () -> service.update(roomChange, "k"));
        assertTrue(roomEx.getMessage().contains("会议室资源关联不允许调整所属会议室或资源"));

        MeetingRoomResourceUpsertRequest resourceChange = createRequest(1L, 10L, 31L);
        resourceChange.setId(40L);
        ServiceException resourceEx = assertThrows(ServiceException.class,
                () -> service.update(resourceChange, "k"));
        assertTrue(resourceEx.getMessage().contains("会议室资源关联不允许调整所属会议室或资源"));

        MeetingRoomResourceUpsertRequest request = createRequest(1L, 10L, 30L);
        request.setId(40L);
        MeetingRoomResource foreign = resource(40L, 2L, 10L, 30L, "PROJECTOR", BigDecimal.ONE,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(resourceMapper.selectById(40L)).thenReturn(foreign);
        ServiceException foreignEx = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(foreignEx.getMessage().contains("会议室资源配置不存在或无权访问"));

        when(resourceMapper.selectById(40L)).thenReturn(null);
        ServiceException missingEx = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(missingEx.getMessage().contains("会议室资源配置不存在或无权访问"));

        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(1L);
        service.update(request, "k");
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 启停

    @Test
    void changeStatus_togglesAndRejectsSameInvalidForeign() {
        MeetingRoomResource current = resource(40L, 1L, 10L, 30L, "PROJECTOR", BigDecimal.ONE,
                MeetingRoomConstants.STATUS_ACTIVE);
        when(resourceMapper.selectById(40L)).thenReturn(current);

        service.changeStatus(1L, 40L, statusRequest("disabled", "停用"), "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).transition(eq(current), eq(MeetingRoomConstants.STATUS_DISABLED), eq("停用"),
                eq(operator), eq("k"), anyString());

        ServiceException same = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 40L, statusRequest("ACTIVE", "无变化"), "k"));
        assertTrue(same.getMessage().contains("会议室资源配置状态不能从 ACTIVE 变更为 ACTIVE"));

        ServiceException invalid = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 40L, statusRequest("FROZEN", "停用"), "k"));
        assertTrue(invalid.getMessage().contains("目标状态不正确：FROZEN"));

        ServiceException foreign = assertThrows(ServiceException.class,
                () -> service.changeStatus(2L, 40L, statusRequest("DISABLED", "停用"), "k"));
        assertTrue(foreign.getMessage().contains("会议室资源配置不存在或无权访问"));

        ServiceException noCompany = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 40L, statusRequest("DISABLED", "停用"), "k"));
        assertTrue(noCompany.getMessage().contains("缺少公司ID"));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_isolatedByCompany() {
        MeetingRoomResource row = resource(40L, 1L, 10L, 30L, "PROJECTOR", new BigDecimal("2.00"),
                MeetingRoomConstants.STATUS_ACTIVE);
        row.setValidTo(null);
        when(resourceMapper.selectById(40L)).thenReturn(row);

        MeetingRoomResourceVO vo = service.detail(1L, 40L);

        assertEquals("40", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getRoomId());
        assertEquals("30", vo.getResourceId());
        assertEquals("PROJECTOR", vo.getResourceRole());
        assertEquals("2.00", vo.getQuantity());
        assertEquals("2026-01-01 00:00:00", vo.getValidFrom());
        assertEquals(null, vo.getValidTo());
        assertEquals("2026-01-02 03:04:05", vo.getCreatedAt());

        ServiceException foreign = assertThrows(ServiceException.class, () -> service.detail(2L, 40L));
        assertTrue(foreign.getMessage().contains("会议室资源配置不存在或无权访问"));

        when(resourceMapper.selectById(40L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class, () -> service.detail(1L, 40L));
        assertTrue(missing.getMessage().contains("会议室资源配置不存在或无权访问"));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_mapsRecordsAndValidatesFilters() {
        MeetingRoomResource row = resource(40L, 1L, 10L, 30L, "PROJECTOR", BigDecimal.ONE,
                MeetingRoomConstants.STATUS_ACTIVE);
        Page<MeetingRoomResource> source = new Page<>(1, 10);
        source.setRecords(List.of(row));
        source.setTotal(1L);
        when(resourceMapper.selectPage(any(Page.class), any())).thenReturn(source);
        MeetingRoomResourceQuery query = new MeetingRoomResourceQuery();
        query.setCompanyId(1L);
        query.setRoomId(10L);
        query.setResourceId(30L);
        query.setResourceRole("projector");
        query.setStatus("active");
        query.setKeyword("投影");

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        MeetingRoomResourceVO vo = result.getRecords().get(0);
        assertEquals("40", vo.getId());
        assertEquals("PROJECTOR", vo.getResourceRole());
        assertEquals("1", vo.getQuantity());

        ServiceException noCompany = assertThrows(ServiceException.class,
                () -> service.page(new MeetingRoomResourceQuery()));
        assertTrue(noCompany.getMessage().contains("缺少公司ID"));

        MeetingRoomResourceQuery badRole = new MeetingRoomResourceQuery();
        badRole.setCompanyId(1L);
        badRole.setResourceRole("LAMP");
        ServiceException roleEx = assertThrows(ServiceException.class, () -> service.page(badRole));
        assertTrue(roleEx.getMessage().contains("资源角色不正确：LAMP"));

        MeetingRoomResourceQuery badStatus = new MeetingRoomResourceQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("ON");
        ServiceException statusEx = assertThrows(ServiceException.class, () -> service.page(badStatus));
        assertTrue(statusEx.getMessage().contains("配置状态不正确：ON"));
    }
}
