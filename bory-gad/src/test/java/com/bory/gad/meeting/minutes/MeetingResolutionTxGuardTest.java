package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingResolution;
import com.bory.gad.meeting.minutes.domain.MeetingResolutionTracking;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingResolutionTrackingMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingResolutionTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议决议事项写事务守卫：新建 OPEN + 进度 0 + 审计 + 幂等键同事务；编辑 CAS 形状（id + company_id + status）；
 * 进度跟踪先插跟踪行再 CAS 主档（同事务失败 0 行 → 409 不写审计/幂等，Spring 回滚跟踪行）；
 * 完成确认同事务追加 100% 跟踪行并写 completion_note/completed_at/confirmed_by/confirmed_at；
 * 逾期/取消 CAS 与审计原因截断。
 */
class MeetingResolutionTxGuardTest extends MinutesGuardTestBase {

    private static final String BIZ = MeetingMinutesConstants.BIZ_RESOLUTION;

    private MeetingResolutionMapper resolutionMapper;

    private MeetingResolutionTrackingMapper trackingMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingResolutionTxService txService;

    @BeforeEach
    void setUp() {
        resolutionMapper = mock(MeetingResolutionMapper.class);
        trackingMapper = mock(MeetingResolutionTrackingMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingResolutionTxService(resolutionMapper, trackingMapper, auditTrail, idempotencyGuard);
        when(resolutionMapper.insert(any(MeetingResolution.class))).thenAnswer(invocation -> {
            invocation.<MeetingResolution>getArgument(0).setId(100L);
            return 1;
        });
        when(trackingMapper.insert(any(MeetingResolutionTracking.class))).thenAnswer(invocation -> {
            invocation.<MeetingResolutionTracking>getArgument(0).setId(300L);
            return 1;
        });
        when(resolutionMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingResolution newResolution() {
        MeetingResolution entity = new MeetingResolution();
        entity.setCompanyId(1L);
        entity.setResolutionNo("GAD-MRS000001");
        entity.setMeetingId(10L);
        entity.setMinutesId(20L);
        entity.setResolutionTitle("成立项目小组");
        entity.setResolutionContent("由张三负责推进");
        entity.setResponsibleEmployeeId(30L);
        entity.setResponsibleDeptId(40L);
        entity.setPlannedStartDate(LocalDate.of(2026, 12, 20));
        entity.setDueDate(LocalDate.of(2026, 12, 31));
        entity.setPriority(MeetingMinutesConstants.PRIORITY_NORMAL);
        entity.setCreatedBy(2L);
        return entity;
    }

    private MeetingResolution current(String status) {
        MeetingResolution entity = newResolution();
        entity.setId(100L);
        entity.setStatus(status);
        entity.setProgressPercent(new BigDecimal("30.50"));
        return entity;
    }

    private MeetingResolution patch() {
        MeetingResolution patch = new MeetingResolution();
        patch.setMinutesId(20L);
        patch.setResolutionTitle("成立项目小组（调整）");
        patch.setResolutionContent("由李四负责推进");
        patch.setResponsibleEmployeeId(31L);
        patch.setResponsibleDeptId(41L);
        patch.setPlannedStartDate(LocalDate.of(2026, 12, 21));
        patch.setDueDate(LocalDate.of(2027, 1, 10));
        patch.setPriority("HIGH");
        return patch;
    }

    private MeetingResolutionTracking newTracking(String progress, String note) {
        MeetingResolutionTracking tracking = new MeetingResolutionTracking();
        tracking.setProgressPercent(new BigDecimal(progress));
        tracking.setProgressNote(note);
        tracking.setIssueDescription("缺少预算");
        tracking.setNextAction("提交预算");
        return tracking;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingResolution> captureUpdate() {
        ArgumentCaptor<Wrapper<MeetingResolution>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(resolutionMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingResolution>) captor.getValue();
    }

    private static boolean paramsContain(LambdaUpdateWrapper<MeetingResolution> wrapper, Object expected) {
        Collection<Object> values = wrapper.getParamNameValuePairs().values();
        return values.stream().anyMatch(value -> expected.equals(value));
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_writesOpenZeroProgressAuditAndIdempotency() {
        MeetingResolution entity = newResolution();

        Long id = txService.create(entity, operator, "key", "fp");

        assertEquals(100L, id);
        assertEquals(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, entity.getStatus());
        assertEquals(0, entity.getProgressPercent().compareTo(BigDecimal.ZERO));
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getUpdatedAt());
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, MeetingMinutesConstants.ACTION_CREATE,
                operator, "成立项目小组");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void create_usesDefaultReasonWhenTitleBlankAndTranslatesDuplicateKey() {
        MeetingResolution blankTitle = newResolution();
        blankTitle.setResolutionTitle("  ");
        txService.create(blankTitle, operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, MeetingMinutesConstants.ACTION_CREATE,
                operator, MeetingMinutesConstants.DEFAULT_RESOLUTION_CREATE_REASON);

        when(resolutionMapper.insert(any(MeetingResolution.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException dup = assertThrows(ServiceException.class,
                () -> txService.create(newResolution(), operator, "key2", "fp2"));
        assertEquals("决议编号已存在", dup.getMessage());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_writesFieldsWithCasAuditAndIdempotency() {
        MeetingResolution current = current(MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS);

        txService.update(current, patch(), operator, "key", "fp");

        LambdaUpdateWrapper<MeetingResolution> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("minutes_id"));
        assertTrue(setSql.contains("resolution_title"));
        assertTrue(setSql.contains("resolution_content"));
        assertTrue(setSql.contains("responsible_employee_id"));
        assertTrue(setSql.contains("responsible_dept_id"));
        assertTrue(setSql.contains("planned_start_date"));
        assertTrue(setSql.contains("due_date"));
        assertTrue(setSql.contains("priority"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(paramsContain(wrapper, "HIGH"));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS));
        assertTrue(paramsContain(wrapper, 100L));
        assertTrue(paramsContain(wrapper, 1L));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS,
                MeetingMinutesConstants.ACTION_UPDATE, operator,
                MeetingMinutesConstants.DEFAULT_RESOLUTION_UPDATE_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void update_conflictThrows409WithoutAuditOrIdempotency() {
        when(resolutionMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN),
                        patch(), operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议决议事项已被他人修改或删除，请刷新后重试", ex.getMessage());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 进度跟踪

    @Test
    void track_insertsTrackingThenUpdatesProgressWithCasAuditAndIdempotency() {
        MeetingResolution current = current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN);
        current.setId(100L);
        MeetingResolutionTracking tracking = newTracking("30.50", "完成方案评审");
        BigDecimal newProgress = new BigDecimal("30.50");

        txService.track(current, tracking, newProgress, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS,
                operator, "key", "fp");

        assertEquals(100L, tracking.getResolutionId());
        assertEquals(2L, tracking.getOperatorId());
        assertNotNull(tracking.getOperatedAt());
        assertNotNull(tracking.getCreatedAt());
        InOrder order = inOrder(trackingMapper, resolutionMapper);
        order.verify(trackingMapper).insert(tracking);
        order.verify(resolutionMapper).update(isNull(), any());

        LambdaUpdateWrapper<MeetingResolution> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("progress_percent"));
        assertTrue(setSql.contains("status"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(paramsContain(wrapper, new BigDecimal("30.50")));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS,
                MeetingMinutesConstants.ACTION_TRACK, operator, "完成方案评审");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void track_usesDefaultReasonWhenProgressNoteBlank() {
        txService.track(current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN), newTracking("0", "  "),
                BigDecimal.ZERO, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN, operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                MeetingMinutesConstants.ACTION_TRACK, operator,
                MeetingMinutesConstants.DEFAULT_RESOLUTION_TRACK_REASON);
    }

    @Test
    void track_conflictThrows409WithoutAuditOrIdempotency() {
        when(resolutionMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.track(current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN),
                        newTracking("60", "推进中"), new BigDecimal("60"),
                        MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS, operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议决议事项已被他人修改或删除，请刷新后重试", ex.getMessage());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 完成确认

    @Test
    void complete_insertsFullProgressTrackingWritesCompletionFieldsAndAudits() {
        MeetingResolution current = current(MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS);
        current.setCreatedBy(5L);
        current.setResponsibleEmployeeId(30L);

        txService.complete(current, "按期完成全部事项", operator, "key", "fp");

        ArgumentCaptor<MeetingResolutionTracking> trackingCaptor =
                ArgumentCaptor.forClass(MeetingResolutionTracking.class);
        InOrder order = inOrder(trackingMapper, resolutionMapper);
        order.verify(trackingMapper).insert(trackingCaptor.capture());
        order.verify(resolutionMapper).update(isNull(), any());
        MeetingResolutionTracking tracking = trackingCaptor.getValue();
        assertEquals(100L, tracking.getResolutionId());
        assertEquals(0, tracking.getProgressPercent().compareTo(new BigDecimal("100")));
        assertEquals("按期完成全部事项", tracking.getProgressNote());
        assertEquals(2L, tracking.getOperatorId());
        assertNotNull(tracking.getOperatedAt());
        assertNotNull(tracking.getCreatedAt());

        LambdaUpdateWrapper<MeetingResolution> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("status"));
        assertTrue(setSql.contains("progress_percent"));
        assertTrue(setSql.contains("completion_note"));
        assertTrue(setSql.contains("completed_at"));
        assertTrue(setSql.contains("confirmed_by"));
        assertTrue(setSql.contains("confirmed_at"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS));
        assertTrue(paramsContain(wrapper, new BigDecimal("100")));
        assertTrue(paramsContain(wrapper, "按期完成全部事项"));
        assertTrue(paramsContain(wrapper, 2L));

        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_IN_PROGRESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_COMPLETED,
                MeetingMinutesConstants.ACTION_COMPLETE, operator, "按期完成全部事项");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void complete_conflictThrows409WithoutAuditOrIdempotency() {
        when(resolutionMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN),
                        "按期完成", operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 标记逾期 / 取消

    @Test
    void overdue_writesOverdueStatusDefaultReasonAuditAndIdempotency() {
        MeetingResolution current = current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN);

        txService.overdue(current, "  ", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingResolution> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("status"));
        assertTrue(wrapper.getSqlSet().contains("updated_at"));
        assertTrue(wrapper.getTargetSql().contains("status"));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_OPEN));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_OPEN,
                MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE,
                MeetingMinutesConstants.ACTION_OVERDUE, operator,
                MeetingMinutesConstants.DEFAULT_RESOLUTION_OVERDUE_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void overdue_and_cancel_conflictThrow409WithoutAuditOrIdempotency() {
        when(resolutionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException overdue = assertThrows(ServiceException.class,
                () -> txService.overdue(current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN),
                        "超期", operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, overdue.getCode());
        ServiceException cancel = assertThrows(ServiceException.class,
                () -> txService.cancel(current(MeetingMinutesConstants.RESOLUTION_STATUS_OPEN),
                        "取消原因", operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, cancel.getCode());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void cancel_writesCancelledStatusAuditReasonAndTruncatesLongReason() {
        MeetingResolution current = current(MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE);
        String longReason = "R".repeat(600);

        txService.cancel(current, longReason, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingResolution> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("status"));
        assertTrue(wrapper.getTargetSql().contains("status"));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_CANCELLED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE));
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), reasonCaptor.capture());
        assertEquals(MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.RESOLUTION_STATUS_OVERDUE,
                MeetingMinutesConstants.RESOLUTION_STATUS_CANCELLED,
                MeetingMinutesConstants.ACTION_CANCEL, operator, reasonCaptor.getValue());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }
}
