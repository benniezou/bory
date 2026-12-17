package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import com.bory.gad.meeting.minutes.domain.MeetingMinutesVersion;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesVersionMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingMinutesTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议纪要写事务守卫：新建写 DRAFT + v1 全量快照 + 审计 + 幂等键同事务；
 * 修订版本号 +1 追加新版本行（原版本只读）、含 CONFIRMED/PUBLISHED 修订回到 DRAFT 并清空确认/发布字段；
 * CAS 条件含 id + company_id + version_no + status，0 行 → 409 CONFLICT 且不写版本/审计/幂等；
 * 确认/发布/归档字段写回、默认原因与审计原因截断。
 */
class MeetingMinutesTxGuardTest extends MinutesGuardTestBase {

    private static final String BIZ = MeetingMinutesConstants.BIZ_MINUTES;

    private MeetingMinutesMapper minutesMapper;

    private MeetingMinutesVersionMapper versionMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingMinutesTxService txService;

    private final LocalDateTime recordedAt = LocalDateTime.of(2026, 12, 18, 10, 0);

    @BeforeEach
    void setUp() {
        minutesMapper = mock(MeetingMinutesMapper.class);
        versionMapper = mock(MeetingMinutesVersionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingMinutesTxService(minutesMapper, versionMapper, auditTrail, idempotencyGuard);
        when(minutesMapper.insert(any(MeetingMinutes.class))).thenAnswer(invocation -> {
            invocation.<MeetingMinutes>getArgument(0).setId(100L);
            return 1;
        });
        when(versionMapper.insert(any(MeetingMinutesVersion.class))).thenAnswer(invocation -> {
            invocation.<MeetingMinutesVersion>getArgument(0).setId(200L);
            return 1;
        });
        when(minutesMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingMinutes newMinutes() {
        MeetingMinutes minutes = new MeetingMinutes();
        minutes.setCompanyId(1L);
        minutes.setMinutesNo("GAD-MM000001");
        minutes.setMeetingId(10L);
        minutes.setMinutesTitle("周例会纪要");
        minutes.setMinutesContent("讨论了Q4计划");
        minutes.setRecorderId(2L);
        minutes.setRecordedAt(recordedAt);
        return minutes;
    }

    private MeetingMinutes current(String status, int versionNo) {
        MeetingMinutes minutes = newMinutes();
        minutes.setId(100L);
        minutes.setStatus(status);
        minutes.setVersionNo(versionNo);
        return minutes;
    }

    private MeetingMinutes patch() {
        MeetingMinutes patch = new MeetingMinutes();
        patch.setMinutesTitle("周例会纪要v2");
        patch.setMinutesContent("补充决议事项");
        patch.setRecorderId(5L);
        patch.setRecordedAt(recordedAt.plusDays(1));
        return patch;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingMinutes> captureUpdate() {
        ArgumentCaptor<Wrapper<MeetingMinutes>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(minutesMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingMinutes>) captor.getValue();
    }

    private ArgumentCaptor<MeetingMinutesVersion> captureVersionInsert() {
        ArgumentCaptor<MeetingMinutesVersion> captor = ArgumentCaptor.forClass(MeetingMinutesVersion.class);
        verify(versionMapper).insert(captor.capture());
        return captor;
    }

    private static boolean paramsContain(LambdaUpdateWrapper<MeetingMinutes> wrapper, Object expected) {
        Collection<Object> values = wrapper.getParamNameValuePairs().values();
        return values.stream().anyMatch(value -> expected.equals(value));
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_writesDraftVersionOneSnapshotAuditAndIdempotency() {
        MeetingMinutes entity = newMinutes();

        Long id = txService.create(entity, "初稿", operator, "key", "fp");

        assertEquals(100L, id);
        assertEquals(MeetingMinutesConstants.MINUTES_STATUS_DRAFT, entity.getStatus());
        assertEquals(1, entity.getVersionNo());
        assertEquals(recordedAt, entity.getRecordedAt());
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getUpdatedAt());

        ArgumentCaptor<MeetingMinutesVersion> versionCaptor = captureVersionInsert();
        MeetingMinutesVersion version = versionCaptor.getValue();
        assertEquals(100L, version.getMinutesId());
        assertEquals(1, version.getVersionNo());
        assertEquals("初稿", version.getChangeReason());
        assertEquals(2L, version.getOperatorId());
        assertNotNull(version.getOperatedAt());
        assertNotNull(version.getCreatedAt());
        String snapshot = version.getContentSnapshot();
        assertTrue(snapshot.contains("\"versionNo\":1"));
        assertTrue(snapshot.contains("\"minutesNo\":\"GAD-MM000001\""));
        assertTrue(snapshot.contains("\"minutesTitle\":\"周例会纪要\""));
        assertTrue(snapshot.contains("\"minutesContent\":\"讨论了Q4计划\""));
        assertTrue(snapshot.contains("\"meetingId\":10"));
        assertTrue(snapshot.contains("\"recorderId\":2"));
        assertTrue(snapshot.contains("\"recordedAt\":\"2026-12-18 10:00:00\""));
        assertTrue(snapshot.contains("\"changeReason\":\"初稿\""));

        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingMinutesConstants.MINUTES_STATUS_DRAFT, MeetingMinutesConstants.ACTION_CREATE,
                operator, "初稿");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void create_usesDefaultReasonAndDefaultsRecordedAtWhenAbsent() {
        MeetingMinutes entity = newMinutes();
        entity.setRecordedAt(null);

        txService.create(entity, "   ", operator, "key", "fp");

        assertNotNull(entity.getRecordedAt());
        MeetingMinutesVersion version = captureVersionInsert().getValue();
        assertEquals(MeetingMinutesConstants.DEFAULT_MINUTES_CREATE_REASON, version.getChangeReason());
        assertTrue(version.getContentSnapshot().contains(MeetingMinutesConstants.DEFAULT_MINUTES_CREATE_REASON));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingMinutesConstants.MINUTES_STATUS_DRAFT, MeetingMinutesConstants.ACTION_CREATE,
                operator, MeetingMinutesConstants.DEFAULT_MINUTES_CREATE_REASON);
    }

    @Test
    void create_translatesDuplicateNumberAndDuplicateVersionIntoServiceExceptions() {
        when(minutesMapper.insert(any(MeetingMinutes.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException numberDup = assertThrows(ServiceException.class,
                () -> txService.create(newMinutes(), "初稿", operator, "key", "fp"));
        assertEquals("纪要编号已存在", numberDup.getMessage());
        verify(versionMapper, never()).insert(any(MeetingMinutesVersion.class));
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void create_translatesDuplicateVersionRowIntoServiceException() {
        when(versionMapper.insert(any(MeetingMinutesVersion.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException versionDup = assertThrows(ServiceException.class,
                () -> txService.create(newMinutes(), "初稿", operator, "key", "fp"));
        assertEquals("会议纪要版本号重复：1", versionDup.getMessage());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 修订

    @Test
    void update_incrementsVersionAppendsNewSnapshotRowAndKeepsHistoryReadOnly() {
        MeetingMinutes current = current(MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 1);

        txService.update(current, patch(), "补充决议", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingMinutes> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("minutes_title"));
        assertTrue(setSql.contains("minutes_content"));
        assertTrue(setSql.contains("recorder_id"));
        assertTrue(setSql.contains("recorded_at"));
        assertTrue(setSql.contains("version_no"));
        assertTrue(setSql.contains("status"));
        assertTrue(setSql.contains("confirmed_by"));
        assertTrue(setSql.contains("confirmed_at"));
        assertTrue(setSql.contains("published_at"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("version_no"));
        assertTrue(whereSql.contains("status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(paramsContain(wrapper, 2));
        assertTrue(paramsContain(wrapper, 1));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_DRAFT));
        assertTrue(paramsContain(wrapper, 100L));
        assertTrue(paramsContain(wrapper, 1L));

        MeetingMinutesVersion version = captureVersionInsert().getValue();
        assertEquals(100L, version.getMinutesId());
        assertEquals(2, version.getVersionNo());
        assertEquals("补充决议", version.getChangeReason());
        assertEquals(2L, version.getOperatorId());
        assertTrue(version.getContentSnapshot().contains("\"versionNo\":2"));
        assertTrue(version.getContentSnapshot().contains("\"minutesTitle\":\"周例会纪要v2\""));
        assertTrue(version.getContentSnapshot().contains("\"minutesContent\":\"补充决议事项\""));
        verify(versionMapper, never()).update(any(), any());
        verify(versionMapper, never()).delete(any());

        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_DRAFT, MeetingMinutesConstants.MINUTES_STATUS_DRAFT,
                MeetingMinutesConstants.ACTION_UPDATE, operator, "补充决议");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void update_revisionFromPublishedResetsToDraftAppendsNextVersionAndAuditsStatusJump() {
        MeetingMinutes current = current(MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 2);

        txService.update(current, patch(), "补充决议", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingMinutes> wrapper = captureUpdate();
        wrapper.getTargetSql();
        assertTrue(paramsContain(wrapper, 3));
        assertTrue(paramsContain(wrapper, 2));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_DRAFT));
        assertTrue(wrapper.getSqlSet().contains("confirmed_by"));
        assertTrue(wrapper.getSqlSet().contains("confirmed_at"));
        assertTrue(wrapper.getSqlSet().contains("published_at"));
        MeetingMinutesVersion version = captureVersionInsert().getValue();
        assertEquals(3, version.getVersionNo());
        assertTrue(version.getContentSnapshot().contains("\"versionNo\":3"));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, MeetingMinutesConstants.MINUTES_STATUS_DRAFT,
                MeetingMinutesConstants.ACTION_UPDATE, operator, "补充决议");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void update_usesVersionedDefaultReasonWhenChangeReasonBlank() {
        MeetingMinutes current = current(MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, 4);

        txService.update(current, patch(), null, operator, "key", "fp");

        String expectedReason = MeetingMinutesConstants.DEFAULT_MINUTES_UPDATE_REASON + "（版本 v5）";
        MeetingMinutesVersion version = captureVersionInsert().getValue();
        assertEquals(5, version.getVersionNo());
        assertEquals(expectedReason, version.getChangeReason());
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, MeetingMinutesConstants.MINUTES_STATUS_DRAFT,
                MeetingMinutesConstants.ACTION_UPDATE, operator, expectedReason);
    }

    @Test
    void update_conflictThrows409WithoutVersionAuditOrIdempotency() {
        when(minutesMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current(MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 1),
                        patch(), "补充决议", operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议纪要已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(versionMapper, never()).insert(any(MeetingMinutesVersion.class));
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 确认

    @Test
    void confirm_writesConfirmedFieldsWithCasAuditAndIdempotency() {
        MeetingMinutes current = current(MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 2);

        txService.confirm(current, "确认无误", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingMinutes> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("status"));
        assertTrue(setSql.contains("confirmed_by"));
        assertTrue(setSql.contains("confirmed_at"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("version_no"));
        assertTrue(whereSql.contains("status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_DRAFT));
        assertTrue(paramsContain(wrapper, 2L));
        assertTrue(paramsContain(wrapper, 2));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_DRAFT, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED,
                MeetingMinutesConstants.ACTION_CONFIRM, operator, "确认无误");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void confirm_usesDefaultReasonWhenReasonBlank() {
        txService.confirm(current(MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 1), "  ", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_DRAFT, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED,
                MeetingMinutesConstants.ACTION_CONFIRM, operator, MeetingMinutesConstants.DEFAULT_MINUTES_CONFIRM_REASON);
    }

    @Test
    void confirm_conflictThrows409WithoutAuditOrIdempotency() {
        when(minutesMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current(MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 1),
                        "确认无误", operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议纪要已被他人修改或删除，请刷新后重试", ex.getMessage());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 发布 / 归档

    @Test
    void publish_writesPublishedAtWithCasAuditAndIdempotency() {
        MeetingMinutes current = current(MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, 1);

        txService.publish(current, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingMinutes> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("status"));
        assertTrue(setSql.contains("published_at"));
        assertTrue(setSql.contains("updated_at"));
        assertTrue(wrapper.getTargetSql().contains("status"));
        assertTrue(wrapper.getTargetSql().contains("version_no"));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED,
                MeetingMinutesConstants.ACTION_PUBLISH, operator, MeetingMinutesConstants.DEFAULT_MINUTES_PUBLISH_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void publish_conflictThrows409WithoutAuditOrIdempotency() {
        when(minutesMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.publish(current(MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, 1),
                        null, operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void archive_writesArchivedStatusWithCasAuditAndIdempotency() {
        MeetingMinutes current = current(MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 3);

        txService.archive(current, "年度归档", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingMinutes> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("status"));
        assertTrue(wrapper.getTargetSql().contains("status"));
        assertTrue(wrapper.getTargetSql().contains("version_no"));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_ARCHIVED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, MeetingMinutesConstants.MINUTES_STATUS_ARCHIVED,
                MeetingMinutesConstants.ACTION_ARCHIVE, operator, "年度归档");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void archive_truncatesLongAuditReasonAndConflictThrows409() {
        txService.archive(current(MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 1),
                "R".repeat(600), operator, "key", "fp");
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), reasonCaptor.capture());
        assertEquals(MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());

        when(minutesMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.archive(current(MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 1),
                        null, operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }
}
