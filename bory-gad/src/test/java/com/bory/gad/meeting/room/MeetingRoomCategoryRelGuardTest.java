package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCategory;
import com.bory.gad.meeting.room.domain.MeetingRoomCategoryRel;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryRelMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCategoryRelServiceImpl;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCategoryRelTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室分类关联编排守卫：按所属会议室公司隔离、同公司/集团级分类可绑定、停用分类禁止绑定、
 * 重复关联拦截、解绑不存在拦截与幂等重放。
 */
class MeetingRoomCategoryRelGuardTest extends MeetingRoomGuardTestBase {

    private static final String BIZ = MeetingRoomConstants.BIZ_CATEGORY_REL;

    private MeetingRoomCategoryRelTxService txService;

    private MeetingRoomCategoryRelMapper relMapper;

    private MeetingRoomCategoryMapper categoryMapper;

    private MeetingRoomMapper roomMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomCategoryRelServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomCategoryRelTxService.class);
        relMapper = mock(MeetingRoomCategoryRelMapper.class);
        categoryMapper = mock(MeetingRoomCategoryMapper.class);
        roomMapper = mock(MeetingRoomMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomCategoryRelServiceImpl(txService, relMapper, categoryMapper, roomMapper,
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

    private MeetingRoomCategory category(long id, Long companyId, String status) {
        MeetingRoomCategory category = new MeetingRoomCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setStatus(status);
        return category;
    }

    private MeetingRoomCategoryRelRequest bindRequest(Long companyId, Long roomId, Long categoryId) {
        MeetingRoomCategoryRelRequest request = new MeetingRoomCategoryRelRequest();
        request.setCompanyId(companyId);
        request.setRoomId(roomId);
        request.setCategoryId(categoryId);
        return request;
    }

    // ------------------------------------------------------------ 绑定

    @Test
    void bind_allowsCompanyAndGroupCategory() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomCategory ownCategory = category(5L, 1L, MeetingRoomConstants.STATUS_ACTIVE);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(categoryMapper.selectById(5L)).thenReturn(ownCategory);
        when(relMapper.selectCount(any())).thenReturn(0L);
        when(txService.bind(any(MeetingRoomCategoryRel.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(200L);

        String result = service.bind(bindRequest(1L, 10L, 5L), "k");

        assertEquals("200", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomCategoryRel> captor = ArgumentCaptor.forClass(MeetingRoomCategoryRel.class);
        verify(txService).bind(captor.capture(), eq(room), eq(operator), eq("k"), anyString());
        assertEquals(10L, captor.getValue().getRoomId());
        assertEquals(5L, captor.getValue().getCategoryId());

        MeetingRoomCategory groupCategory = category(6L, null, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.selectById(6L)).thenReturn(groupCategory);
        when(txService.bind(any(MeetingRoomCategoryRel.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(201L);

        String groupResult = service.bind(bindRequest(1L, 10L, 6L), "k");

        assertEquals("201", groupResult);
    }

    @Test
    void bind_rejectsDisabledCategoryAndDuplicateRel() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(categoryMapper.selectById(7L)).thenReturn(category(7L, 1L, MeetingRoomConstants.STATUS_DISABLED));

        ServiceException disabledEx = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, 10L, 7L), "k"));
        assertTrue(disabledEx.getMessage().contains("会议室分类已停用，不允许绑定"));

        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null, MeetingRoomConstants.STATUS_ACTIVE));
        when(relMapper.selectCount(any())).thenReturn(1L);
        ServiceException duplicateEx = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, 10L, 5L), "k"));
        assertTrue(duplicateEx.getMessage().contains("会议室分类关联已存在"));
        verify(txService, never()).bind(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void bind_rejectsForeignOrMissingRoomAndForeignOrMissingCategory() {
        when(roomMapper.selectById(10L)).thenReturn(null);
        ServiceException missingRoom = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, 10L, 5L), "k"));
        assertTrue(missingRoom.getMessage().contains("会议室不存在或无权访问"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        ServiceException foreignRoom = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, 10L, 5L), "k"));
        assertTrue(foreignRoom.getMessage().contains("会议室不存在或无权访问"));
        verify(companyScopeResolver, never()).assertWritable(any(), any());

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(categoryMapper.selectById(5L)).thenReturn(null);
        ServiceException missingCategory = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, 10L, 5L), "k"));
        assertTrue(missingCategory.getMessage().contains("会议室分类不存在或无权访问"));

        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 2L, MeetingRoomConstants.STATUS_ACTIVE));
        ServiceException foreignCategory = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, 10L, 5L), "k"));
        assertTrue(foreignCategory.getMessage().contains("会议室分类不存在或无权访问"));
        verify(txService, never()).bind(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void bind_replaysIdempotentResultBeforeLoadingRoom() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(200L);

        String result = service.bind(bindRequest(1L, 10L, 5L), "k");

        assertEquals("200", result);
        verify(roomMapper, never()).selectById(any());
        verify(txService, never()).bind(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void bind_requiresCompanyRoomAndCategory() {
        ServiceException companyEx = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(null, 10L, 5L), "k"));
        assertTrue(companyEx.getMessage().contains("缺少公司ID"));

        ServiceException roomEx = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, null, 5L), "k"));
        assertTrue(roomEx.getMessage().contains("会议室ID不能为空"));

        ServiceException categoryEx = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(1L, 10L, 0L), "k"));
        assertTrue(categoryEx.getMessage().contains("分类ID不能为空"));
    }

    // ------------------------------------------------------------ 解绑

    @Test
    void unbind_delegatesAndRejectsMissingRelation() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomCategoryRel rel = new MeetingRoomCategoryRel();
        rel.setId(300L);
        rel.setRoomId(10L);
        rel.setCategoryId(5L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(relMapper.selectOne(any())).thenReturn(rel);

        service.unbind(1L, 10L, 5L, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).unbind(eq(rel), eq(room), eq(operator), eq("k"), anyString());

        when(relMapper.selectOne(any())).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.unbind(1L, 10L, 5L, "k"));
        assertTrue(ex.getMessage().contains("会议室分类关联不存在"));
    }

    @Test
    void unbind_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.unbind(1L, 10L, 5L, "k");

        verify(roomMapper, never()).selectById(any());
        verify(relMapper, never()).selectOne(any());
        verify(txService, never()).unbind(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 分页

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_filtersByRoomAndMapsRecords() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        MeetingRoomCategoryRel rel = new MeetingRoomCategoryRel();
        rel.setId(300L);
        rel.setRoomId(10L);
        rel.setCategoryId(5L);
        rel.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        Page<MeetingRoomCategoryRel> source = new Page<>(1, 10);
        source.setRecords(List.of(rel));
        source.setTotal(1L);
        when(relMapper.selectPage(any(Page.class), any())).thenReturn(source);
        MeetingRoomCategoryRelQuery query = new MeetingRoomCategoryRelQuery();
        query.setCompanyId(1L);
        query.setRoomId(10L);
        query.setCategoryId(5L);

        var result = service.page(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("300", result.getRecords().get(0).getId());
        assertEquals("10", result.getRecords().get(0).getRoomId());
        assertEquals("5", result.getRecords().get(0).getCategoryId());
        assertEquals("2026-01-02 03:04:05", result.getRecords().get(0).getCreatedAt());
        verify(companyScopeResolver, never()).assertWritable(any(), any());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_withoutRoomScopesByCompanyRoomsAndShortCircuitsWhenEmpty() {
        when(roomMapper.selectList(any())).thenReturn(List.of());
        MeetingRoomCategoryRelQuery emptyQuery = new MeetingRoomCategoryRelQuery();
        emptyQuery.setCompanyId(1L);

        var empty = service.page(emptyQuery);

        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
        verify(relMapper, never()).selectPage(any(), any());

        MeetingRoom roomRef = new MeetingRoom();
        roomRef.setId(10L);
        when(roomMapper.selectList(any())).thenReturn(List.of(roomRef));
        MeetingRoomCategoryRel rel = new MeetingRoomCategoryRel();
        rel.setId(301L);
        rel.setRoomId(10L);
        rel.setCategoryId(5L);
        Page<MeetingRoomCategoryRel> source = new Page<>(1, 10);
        source.setRecords(List.of(rel));
        source.setTotal(1L);
        when(relMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(emptyQuery);

        assertEquals(1, result.getRecords().size());
        assertEquals("301", result.getRecords().get(0).getId());
    }

    @Test
    void page_validatesCompanyAndRoomOwnership() {
        ServiceException noCompany = assertThrows(ServiceException.class,
                () -> service.page(new MeetingRoomCategoryRelQuery()));
        assertTrue(noCompany.getMessage().contains("缺少公司ID"));

        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        MeetingRoomCategoryRelQuery foreignQuery = new MeetingRoomCategoryRelQuery();
        foreignQuery.setCompanyId(1L);
        foreignQuery.setRoomId(10L);
        ServiceException foreign = assertThrows(ServiceException.class, () -> service.page(foreignQuery));
        assertTrue(foreign.getMessage().contains("会议室不存在或无权访问"));
        verify(relMapper, never()).selectPage(any(), any());
    }
}
