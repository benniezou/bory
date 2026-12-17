package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.domain.MeetingRoomCategoryRel;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import com.bory.gad.meeting.room.domain.MeetingRoomResource;
import com.bory.gad.meeting.room.mapper.MeetingRoomCalendarMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryRelMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomOpeningMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomResourceMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCalendarTxService;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCategoryRelTxService;
import com.bory.gad.meeting.room.service.impl.MeetingRoomLayoutTxService;
import com.bory.gad.meeting.room.service.impl.MeetingRoomOpeningTxService;
import com.bory.gad.meeting.room.service.impl.MeetingRoomResourceTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室配置类写事务守卫（分类关联/布局/办公资源/开放时段/特殊日历）：
 * 落库、审计留痕（含原因截断）、幂等记录、唯一冲突翻译、零行更新 409 冲突且无副作用、
 * 默认布局互斥先清后插、空值安全 CAS。
 */
class MeetingRoomConfigTxGuardTest extends MeetingRoomGuardTestBase {

    private MeetingRoomCategoryRelMapper relMapper;

    private MeetingRoomLayoutMapper layoutMapper;

    private MeetingRoomResourceMapper resourceMapper;

    private MeetingRoomOpeningMapper openingMapper;

    private MeetingRoomCalendarMapper calendarMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingRoomCategoryRelTxService relTxService;

    private MeetingRoomLayoutTxService layoutTxService;

    private MeetingRoomResourceTxService resourceTxService;

    private MeetingRoomOpeningTxService openingTxService;

    private MeetingRoomCalendarTxService calendarTxService;

    @BeforeEach
    void setUp() {
        relMapper = mock(MeetingRoomCategoryRelMapper.class);
        layoutMapper = mock(MeetingRoomLayoutMapper.class);
        resourceMapper = mock(MeetingRoomResourceMapper.class);
        openingMapper = mock(MeetingRoomOpeningMapper.class);
        calendarMapper = mock(MeetingRoomCalendarMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        relTxService = new MeetingRoomCategoryRelTxService(relMapper, auditTrail, idempotencyGuard);
        layoutTxService = new MeetingRoomLayoutTxService(layoutMapper, auditTrail, idempotencyGuard);
        resourceTxService = new MeetingRoomResourceTxService(resourceMapper, auditTrail, idempotencyGuard);
        openingTxService = new MeetingRoomOpeningTxService(openingMapper, auditTrail, idempotencyGuard);
        calendarTxService = new MeetingRoomCalendarTxService(calendarMapper, auditTrail, idempotencyGuard);
    }

    // ------------------------------------------------------------ 辅助

    private MeetingRoom room(long id, long companyId) {
        MeetingRoom room = new MeetingRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomCode("GAD-MR-000001");
        room.setRoomName("一号会议室");
        return room;
    }

    private MeetingRoomCategoryRel rel(long id, long roomId, long categoryId) {
        MeetingRoomCategoryRel rel = new MeetingRoomCategoryRel();
        rel.setId(id);
        rel.setRoomId(roomId);
        rel.setCategoryId(categoryId);
        return rel;
    }

    private MeetingRoomLayout layout(long id, long roomId, String layoutCode, String status, int isDefault) {
        MeetingRoomLayout layout = new MeetingRoomLayout();
        layout.setId(id);
        layout.setRoomId(roomId);
        layout.setLayoutCode(layoutCode);
        layout.setLayoutName("剧院式");
        layout.setLayoutType("THEATER");
        layout.setSeatCount(20);
        layout.setIsDefault(isDefault);
        layout.setStatus(status);
        return layout;
    }

    private MeetingRoomResource resource(long id, long companyId, long roomId, long resourceId, String status) {
        MeetingRoomResource resource = new MeetingRoomResource();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setRoomId(roomId);
        resource.setResourceId(resourceId);
        resource.setResourceRole("PROJECTOR");
        resource.setQuantity(BigDecimal.ONE);
        resource.setIsRequired(0);
        resource.setIsPermanent(1);
        resource.setStatus(status);
        return resource;
    }

    private MeetingRoomOpening opening(long id, long roomId, int weekday, LocalTime start) {
        MeetingRoomOpening opening = new MeetingRoomOpening();
        opening.setId(id);
        opening.setRoomId(roomId);
        opening.setWeekday(weekday);
        opening.setStartTime(start);
        opening.setEndTime(start.plusHours(3));
        opening.setIsOpen(1);
        return opening;
    }

    private MeetingRoomCalendar calendar(long id, long companyId, LocalDate date, String type,
                                          LocalTime start, LocalTime end) {
        MeetingRoomCalendar calendar = new MeetingRoomCalendar();
        calendar.setId(id);
        calendar.setCompanyId(companyId);
        calendar.setRoomId(10L);
        calendar.setCalendarDate(date);
        calendar.setCalendarType(type);
        calendar.setStartTime(start);
        calendar.setEndTime(end);
        calendar.setReason("原因");
        return calendar;
    }

    // ------------------------------------------------------------ 分类关联绑定/解绑

    @Test
    void categoryRel_bindPersistsAuditAndRecords() {
        MeetingRoomCategoryRel rel = rel(200L, 10L, 5L);
        MeetingRoom room = room(10L, 1L);

        Long result = relTxService.bind(rel, room, operator, "k", "fp");

        assertEquals(200L, result);
        verify(relMapper).insert(rel);
        assertNotNull(rel.getCreatedAt());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_CATEGORY_REL, 200L, "BUSINESS",
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_BIND, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_CATEGORY_REL, "k", "fp", 200L, 1L, 2L);
    }

    @Test
    void categoryRel_bindTranslatesDuplicateKey() {
        MeetingRoomCategoryRel rel = rel(201L, 10L, 5L);
        when(relMapper.insert(any(MeetingRoomCategoryRel.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> relTxService.bind(rel, room(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("会议室分类关联已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void categoryRel_unbindDeletesAuditsAndRecords() {
        MeetingRoomCategoryRel rel = rel(202L, 10L, 5L);
        when(relMapper.delete(any())).thenReturn(1);

        relTxService.unbind(rel, room(10L, 1L), operator, "k", "fp");

        verify(relMapper).delete(any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_CATEGORY_REL, 202L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, "DELETED", MeetingRoomConstants.ACTION_UNBIND,
                operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_CATEGORY_REL, "k", "fp", 202L, 1L, 2L);
    }

    @Test
    void categoryRel_unbindRejectsZeroRows() {
        MeetingRoomCategoryRel rel = rel(203L, 10L, 5L);
        when(relMapper.delete(any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> relTxService.unbind(rel, room(10L, 1L), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室分类关联已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 布局

    @Test
    void layout_createNonDefaultPersistsAuditAndSkipsDefaultClearing() {
        MeetingRoomLayout layout = layout(300L, 10L, "L-01", MeetingRoomConstants.STATUS_ACTIVE, 0);

        Long result = layoutTxService.create(layout, room(10L, 1L), operator, "k", "fp");

        assertEquals(300L, result);
        verify(layoutMapper, never()).update(isNull(), any());
        verify(layoutMapper).insert(layout);
        assertNotNull(layout.getCreatedAt());
        assertNotNull(layout.getUpdatedAt());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_LAYOUT, 300L, "BUSINESS",
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_CREATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_LAYOUT, "k", "fp", 300L, 1L, 2L);
    }

    @Test
    void layout_createDefaultClearsExistingDefaultsBeforeInsert() {
        MeetingRoomLayout layout = layout(301L, 10L, "L-02", MeetingRoomConstants.STATUS_ACTIVE, 1);
        when(layoutMapper.update(isNull(), any())).thenReturn(1);

        Long result = layoutTxService.create(layout, room(10L, 1L), operator, "k", "fp");

        assertEquals(301L, result);
        InOrder order = inOrder(layoutMapper);
        order.verify(layoutMapper).update(isNull(), any());
        order.verify(layoutMapper).insert(layout);
        verify(layoutMapper, times(1)).update(isNull(), any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_LAYOUT, 301L, "BUSINESS",
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_CREATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_LAYOUT, "k", "fp", 301L, 1L, 2L);
    }

    @Test
    void layout_createTranslatesDuplicateKey() {
        MeetingRoomLayout layout = layout(302L, 10L, "L-03", MeetingRoomConstants.STATUS_ACTIVE, 0);
        when(layoutMapper.insert(any(MeetingRoomLayout.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> layoutTxService.create(layout, room(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("布局编码已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void layout_updatePersistsAuditAndRecords() {
        MeetingRoomLayout current = layout(310L, 10L, "L-10", MeetingRoomConstants.STATUS_ACTIVE, 0);
        MeetingRoomLayout patch = layout(310L, 10L, "L-10", MeetingRoomConstants.STATUS_ACTIVE, 0);
        patch.setLayoutName("新布局");
        when(layoutMapper.update(isNull(), any())).thenReturn(1);

        layoutTxService.update(current, patch, room(10L, 1L), operator, "k", "fp");

        verify(layoutMapper, times(1)).update(isNull(), any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_LAYOUT, 310L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_LAYOUT, "k", "fp", 310L, 1L, 2L);
    }

    @Test
    void layout_updateDefaultClearsOthersThenUpdates() {
        MeetingRoomLayout current = layout(311L, 10L, "L-11", MeetingRoomConstants.STATUS_ACTIVE, 0);
        MeetingRoomLayout patch = layout(311L, 10L, "L-11", MeetingRoomConstants.STATUS_ACTIVE, 1);
        when(layoutMapper.update(isNull(), any())).thenReturn(1);

        layoutTxService.update(current, patch, room(10L, 1L), operator, "k", "fp");

        verify(layoutMapper, times(2)).update(isNull(), any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_LAYOUT, 311L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_LAYOUT, "k", "fp", 311L, 1L, 2L);
    }

    @Test
    void layout_updateRejectsZeroRows() {
        MeetingRoomLayout current = layout(312L, 10L, "L-12", MeetingRoomConstants.STATUS_ACTIVE, 0);
        MeetingRoomLayout patch = layout(312L, 10L, "L-12", MeetingRoomConstants.STATUS_ACTIVE, 0);
        when(layoutMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> layoutTxService.update(current, patch, room(10L, 1L), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室座位布局已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void layout_transitionTruncatesAuditReasonAndRecords() {
        MeetingRoomLayout current = layout(320L, 10L, "L-20", MeetingRoomConstants.STATUS_ACTIVE, 0);
        String longReason = "z".repeat(700);
        when(layoutMapper.update(isNull(), any())).thenReturn(1);

        layoutTxService.transition(current, MeetingRoomConstants.STATUS_DISABLED, longReason,
                room(10L, 1L), operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(MeetingRoomConstants.BIZ_LAYOUT), eq(320L), eq("BUSINESS"),
                eq(MeetingRoomConstants.STATUS_ACTIVE), eq(MeetingRoomConstants.STATUS_DISABLED),
                eq(MeetingRoomConstants.ACTION_STATUS), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_LAYOUT, "k", "fp", 320L, 1L, 2L);
    }

    @Test
    void layout_transitionRejectsZeroRows() {
        MeetingRoomLayout current = layout(321L, 10L, "L-21", MeetingRoomConstants.STATUS_ACTIVE, 0);
        when(layoutMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> layoutTxService.transition(current, MeetingRoomConstants.STATUS_DISABLED, "停用",
                        room(10L, 1L), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室座位布局已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 办公资源

    @Test
    void resource_createPersistsAuditAndRecords() {
        MeetingRoomResource resource = resource(400L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);

        Long result = resourceTxService.create(resource, room(10L, 1L), operator, "k", "fp");

        assertEquals(400L, result);
        verify(resourceMapper).insert(resource);
        assertNotNull(resource.getCreatedAt());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_RESOURCE, 400L, "BUSINESS",
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_CREATE,
                operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_RESOURCE, "k", "fp", 400L, 1L, 2L);
    }

    @Test
    void resource_createTranslatesDuplicateKey() {
        MeetingRoomResource resource = resource(401L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);
        when(resourceMapper.insert(any(MeetingRoomResource.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> resourceTxService.create(resource, room(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("会议室办公资源关联已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void resource_updatePersistsAuditAndRecords() {
        MeetingRoomResource current = resource(410L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);
        MeetingRoomResource patch = resource(410L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);
        patch.setQuantity(new BigDecimal("2"));
        when(resourceMapper.update(isNull(), any())).thenReturn(1);

        resourceTxService.update(current, patch, operator, "k", "fp");

        verify(resourceMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_RESOURCE, 410L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_RESOURCE, "k", "fp", 410L, 1L, 2L);
    }

    @Test
    void resource_updateRejectsZeroRows() {
        MeetingRoomResource current = resource(411L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);
        MeetingRoomResource patch = resource(411L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);
        when(resourceMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> resourceTxService.update(current, patch, operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室办公资源配置已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void resource_transitionTruncatesAuditReasonAndRecords() {
        MeetingRoomResource current = resource(420L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);
        String longReason = "q".repeat(650);
        when(resourceMapper.update(isNull(), any())).thenReturn(1);

        resourceTxService.transition(current, MeetingRoomConstants.STATUS_DISABLED, longReason,
                operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(MeetingRoomConstants.BIZ_RESOURCE), eq(420L), eq("BUSINESS"),
                eq(MeetingRoomConstants.STATUS_ACTIVE), eq(MeetingRoomConstants.STATUS_DISABLED),
                eq(MeetingRoomConstants.ACTION_STATUS), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_RESOURCE, "k", "fp", 420L, 1L, 2L);
    }

    @Test
    void resource_transitionRejectsZeroRows() {
        MeetingRoomResource current = resource(421L, 1L, 10L, 30L, MeetingRoomConstants.STATUS_ACTIVE);
        when(resourceMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> resourceTxService.transition(current, MeetingRoomConstants.STATUS_DISABLED, "停用",
                        operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室办公资源配置已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 开放时段

    @Test
    void opening_createPersistsAuditAndRecords() {
        MeetingRoomOpening opening = opening(600L, 10L, 1, LocalTime.of(9, 0));

        Long result = openingTxService.create(opening, room(10L, 1L), operator, "k", "fp");

        assertEquals(600L, result);
        verify(openingMapper).insert(opening);
        assertNotNull(opening.getCreatedAt());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_OPENING, 600L, "BUSINESS",
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_CREATE,
                operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_OPENING, "k", "fp", 600L, 1L, 2L);
    }

    @Test
    void opening_updatePersistsAuditAndRecords() {
        MeetingRoomOpening current = opening(610L, 10L, 1, LocalTime.of(9, 0));
        MeetingRoomOpening patch = opening(610L, 10L, 2, LocalTime.of(13, 0));
        when(openingMapper.update(isNull(), any())).thenReturn(1);

        openingTxService.update(current, patch, room(10L, 1L), operator, "k", "fp");

        verify(openingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_OPENING, 610L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_OPENING, "k", "fp", 610L, 1L, 2L);
    }

    @Test
    void opening_updateRejectsZeroRows() {
        MeetingRoomOpening current = opening(611L, 10L, 1, LocalTime.of(9, 0));
        MeetingRoomOpening patch = opening(611L, 10L, 1, LocalTime.of(10, 0));
        when(openingMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> openingTxService.update(current, patch, room(10L, 1L), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室开放时段已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void opening_deleteDeletesAuditsAndRecords() {
        MeetingRoomOpening current = opening(620L, 10L, 1, LocalTime.of(9, 0));
        when(openingMapper.delete(any())).thenReturn(1);

        openingTxService.delete(current, room(10L, 1L), operator, "k", "fp");

        verify(openingMapper).delete(any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_OPENING, 620L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, "DELETED", MeetingRoomConstants.ACTION_DELETE,
                operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_OPENING, "k", "fp", 620L, 1L, 2L);
    }

    @Test
    void opening_deleteRejectsZeroRows() {
        MeetingRoomOpening current = opening(621L, 10L, 1, LocalTime.of(9, 0));
        when(openingMapper.delete(any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> openingTxService.delete(current, room(10L, 1L), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室开放时段已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 特殊日历

    @Test
    void calendar_createSetsCreatedByPersistsAuditAndRecords() {
        MeetingRoomCalendar calendar = calendar(700L, 1L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0));

        Long result = calendarTxService.create(calendar, room(10L, 1L), operator, "k", "fp");

        assertEquals(700L, result);
        verify(calendarMapper).insert(calendar);
        assertNotNull(calendar.getCreatedAt());
        assertEquals(2L, calendar.getCreatedBy());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_CALENDAR, 700L, "BUSINESS",
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_CREATE,
                operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_CALENDAR, "k", "fp", 700L, 1L, 2L);
    }

    @Test
    void calendar_createTranslatesDuplicateKey() {
        MeetingRoomCalendar calendar = calendar(701L, 1L, LocalDate.of(2026, 10, 1),
                MeetingRoomConstants.CALENDAR_TYPE_CLOSED, null, null);
        when(calendarMapper.insert(any(MeetingRoomCalendar.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> calendarTxService.create(calendar, room(10L, 1L), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("会议室特殊日历在该日期与开始时间已存在记录"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void calendar_updateOpenRowCarriesStartTimeGuardAndRecords() {
        MeetingRoomCalendar current = calendar(710L, 1L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0));
        MeetingRoomCalendar patch = calendar(710L, 1L, LocalDate.of(2026, 10, 1),
                MeetingRoomConstants.CALENDAR_TYPE_CLOSED, null, null);
        when(calendarMapper.update(isNull(), any())).thenReturn(1);

        calendarTxService.update(current, patch, room(10L, 1L), operator, "k", "fp");

        ArgumentCaptor<Wrapper<MeetingRoomCalendar>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(calendarMapper).update(isNull(), wrapperCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue();
        wrapper.getTargetSql();
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(LocalTime.of(9, 0)));
        assertTrue(params.contains(MeetingRoomConstants.CALENDAR_TYPE_OPEN));
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_CALENDAR, 710L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_CALENDAR, "k", "fp", 710L, 1L, 2L);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void calendar_updateClosedRowUsesNullSafeStartTimeGuardAndRecords() {
        MeetingRoomCalendar current = calendar(711L, 1L, LocalDate.of(2026, 10, 1),
                MeetingRoomConstants.CALENDAR_TYPE_CLOSED, null, null);
        MeetingRoomCalendar patch = calendar(711L, 1L, LocalDate.of(2026, 10, 2),
                MeetingRoomConstants.CALENDAR_TYPE_CLOSED, null, null);
        when(calendarMapper.update(isNull(), any())).thenReturn(1);

        calendarTxService.update(current, patch, room(10L, 1L), operator, "k", "fp");

        ArgumentCaptor<Wrapper<MeetingRoomCalendar>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(calendarMapper).update(isNull(), wrapperCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue();
        wrapper.getTargetSql();
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.stream().noneMatch(v -> v instanceof LocalTime));
        assertTrue(params.contains(LocalDate.of(2026, 10, 1)));
        assertTrue(params.contains(MeetingRoomConstants.CALENDAR_TYPE_CLOSED));
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_CALENDAR, 711L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_CALENDAR, "k", "fp", 711L, 1L, 2L);
    }

    @Test
    void calendar_updateRejectsZeroRows() {
        MeetingRoomCalendar current = calendar(712L, 1L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0));
        MeetingRoomCalendar patch = calendar(712L, 1L, LocalDate.of(2026, 5, 2),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0));
        when(calendarMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> calendarTxService.update(current, patch, room(10L, 1L), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室特殊日历已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void calendar_deleteDeletesAuditsAndRecords() {
        MeetingRoomCalendar current = calendar(720L, 1L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0));
        when(calendarMapper.delete(any())).thenReturn(1);

        calendarTxService.delete(current, room(10L, 1L), operator, "k", "fp");

        verify(calendarMapper).delete(any());
        verify(auditTrail).logStatus(1L, MeetingRoomConstants.BIZ_CALENDAR, 720L, "BUSINESS",
                MeetingRoomConstants.STATUS_ACTIVE, "DELETED", MeetingRoomConstants.ACTION_DELETE,
                operator, null);
        verify(idempotencyGuard).record(MeetingRoomConstants.BIZ_CALENDAR, "k", "fp", 720L, 1L, 2L);
    }

    @Test
    void calendar_deleteRejectsZeroRows() {
        MeetingRoomCalendar current = calendar(721L, 1L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0));
        when(calendarMapper.delete(any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> calendarTxService.delete(current, room(10L, 1L), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室特殊日历已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
