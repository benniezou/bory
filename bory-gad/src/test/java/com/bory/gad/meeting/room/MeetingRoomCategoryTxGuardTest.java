package com.bory.gad.meeting.room;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoomCategory;
import com.bory.gad.meeting.room.mapper.MeetingRoomCategoryMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCategoryTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室分类写事务守卫：集团级跳过公司级状态审计、编码唯一冲突翻译、
 * 空值安全 CAS、审计原因截断与幂等记录。
 */
class MeetingRoomCategoryTxGuardTest extends MeetingRoomGuardTestBase {

    private static final String BIZ = MeetingRoomConstants.BIZ_CATEGORY;

    private MeetingRoomCategoryMapper categoryMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingRoomCategoryTxService txService;

    @BeforeEach
    void setUp() {
        categoryMapper = mock(MeetingRoomCategoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingRoomCategoryTxService(categoryMapper, auditTrail, idempotencyGuard);
    }

    private MeetingRoomCategory category(long id, Long companyId, String status) {
        MeetingRoomCategory category = new MeetingRoomCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setCategoryLevel(1);
        category.setStatus(status);
        return category;
    }

    @Test
    void create_groupCategorySkipsAudit() {
        MeetingRoomCategory category = category(100L, null, MeetingRoomConstants.STATUS_ACTIVE);

        Long result = txService.create(category, operator, "k", "fp");

        assertEquals(100L, result);
        verify(categoryMapper).insert(category);
        assertNotNull(category.getCreatedAt());
        assertNotNull(category.getUpdatedAt());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 100L, null, 2L);
    }

    @Test
    void create_companyCategoryLogsAudit() {
        MeetingRoomCategory category = category(101L, 3L, MeetingRoomConstants.STATUS_ACTIVE);

        Long result = txService.create(category, operator, "k", "fp");

        assertEquals(101L, result);
        verify(auditTrail).logStatus(3L, BIZ, 101L, "BUSINESS", null, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_CREATE, operator, null);
        verify(idempotencyGuard).record(BIZ, "k", "fp", 101L, 3L, 2L);
    }

    @Test
    void create_translatesDuplicateKeyException() {
        MeetingRoomCategory category = category(102L, null, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.insert(any(MeetingRoomCategory.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(category, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("分类编码已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_groupCategoryChecksNullSafeAndSkipsAudit() {
        MeetingRoomCategory current = category(10L, null, MeetingRoomConstants.STATUS_ACTIVE);
        MeetingRoomCategory patch = category(10L, null, MeetingRoomConstants.STATUS_ACTIVE);
        patch.setCategoryName("新名称");
        when(categoryMapper.update(isNull(), any())).thenReturn(1);

        txService.update(current, patch, operator, "k", "fp");

        verify(categoryMapper).update(isNull(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 10L, null, 2L);
    }

    @Test
    void update_companyCategoryAuditsAndRecords() {
        MeetingRoomCategory current = category(11L, 1L, MeetingRoomConstants.STATUS_ACTIVE);
        MeetingRoomCategory patch = category(11L, 1L, MeetingRoomConstants.STATUS_ACTIVE);
        patch.setCategoryName("新名称");
        when(categoryMapper.update(isNull(), any())).thenReturn(1);

        txService.update(current, patch, operator, "k", "fp");

        verify(auditTrail).logStatus(1L, BIZ, 11L, "BUSINESS", MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(BIZ, "k", "fp", 11L, 1L, 2L);
    }

    @Test
    void update_rejectsZeroRowsWithConflict() {
        MeetingRoomCategory current = category(12L, 1L, MeetingRoomConstants.STATUS_ACTIVE);
        MeetingRoomCategory patch = category(12L, 1L, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室分类已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_companyCategoryTwiceOnSameUpdateWrapper() {
        // 防止 Mockito 将 isNull() 误当具体参数：company 分类更新仍需走 update(null, wrapper)
        MeetingRoomCategory current = category(13L, 2L, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.update(isNull(), any())).thenReturn(1);

        txService.update(current, category(13L, 2L, MeetingRoomConstants.STATUS_ACTIVE), operator, "k", "fp");

        verify(categoryMapper).update(isNull(), any());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 13L, 2L, 2L);
    }

    @Test
    void transition_companyCategoryTruncatesAuditReason() {
        MeetingRoomCategory current = category(14L, 1L, MeetingRoomConstants.STATUS_ACTIVE);
        String longReason = "y".repeat(700);
        when(categoryMapper.update(isNull(), any())).thenReturn(1);

        txService.transition(current, MeetingRoomConstants.STATUS_DISABLED, longReason,
                operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(14L), eq("BUSINESS"),
                eq(MeetingRoomConstants.STATUS_ACTIVE), eq(MeetingRoomConstants.STATUS_DISABLED),
                eq(MeetingRoomConstants.ACTION_STATUS), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 14L, 1L, 2L);
    }

    @Test
    void transition_groupCategorySkipsAudit() {
        MeetingRoomCategory current = category(15L, null, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.update(isNull(), any())).thenReturn(1);

        txService.transition(current, MeetingRoomConstants.STATUS_DISABLED, "停用", operator, "k", "fp");

        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 15L, null, 2L);
    }

    @Test
    void transition_rejectsZeroRowsWithConflict() {
        MeetingRoomCategory current = category(16L, 1L, MeetingRoomConstants.STATUS_ACTIVE);
        when(categoryMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.transition(current, MeetingRoomConstants.STATUS_DISABLED, "停用",
                        operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室分类已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
