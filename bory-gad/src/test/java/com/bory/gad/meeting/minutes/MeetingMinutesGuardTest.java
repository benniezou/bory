package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import com.bory.gad.meeting.minutes.domain.MeetingMinutesVersion;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesQuery;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesUpsertRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingMinutesVersionMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingMinutesServiceImpl;
import com.bory.gad.meeting.minutes.service.impl.MeetingMinutesTxService;
import com.bory.gad.meeting.minutes.vo.MeetingMinutesVO;
import com.bory.gad.meeting.minutes.vo.MeetingMinutesVersionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.Arrays;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议纪要编排守卫：编号防手工与自动发号、纪要标题/会议必填与跨公司会议门禁、
 * 记录人默认当前操作人、状态机 DRAFT→CONFIRMED→PUBLISHED→ARCHIVED 来源白名单、
 * 确认人不得为纪要记录人、纪要所属会议不可变更、版本历史只追加与按版本查询、幂等重放。
 */
class MeetingMinutesGuardTest extends MinutesGuardTestBase {

    private MeetingMinutesTxService txService;

    private MeetingMinutesMapper minutesMapper;

    private MeetingMinutesVersionMapper versionMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingMinutesServiceImpl service;

    private final LocalDateTime recordedAt = LocalDateTime.of(2026, 12, 18, 10, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingMinutesTxService.class);
        minutesMapper = mock(MeetingMinutesMapper.class);
        versionMapper = mock(MeetingMinutesVersionMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingMinutesServiceImpl(txService, minutesMapper, versionMapper,
                meetingInfoMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(MeetingMinutesConstants.NUMBER_MINUTES, null)).thenReturn("GAD-MM000001");
    }

    private MeetingInfo meeting(long id, long companyId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(id);
        meeting.setCompanyId(companyId);
        meeting.setStatus("PLANNED");
        return meeting;
    }

    private MeetingMinutes minutesEntity(long id, long companyId, String status, Long recorderId, Integer versionNo) {
        MeetingMinutes entity = new MeetingMinutes();
        entity.setId(id);
        entity.setCompanyId(companyId);
        entity.setMinutesNo("GAD-MM000001");
        entity.setMeetingId(10L);
        entity.setMinutesTitle("周例会纪要");
        entity.setMinutesContent("讨论了Q4计划");
        entity.setRecorderId(recorderId);
        entity.setRecordedAt(recordedAt);
        entity.setVersionNo(versionNo);
        entity.setStatus(status);
        entity.setCreatedAt(recordedAt);
        entity.setUpdatedAt(recordedAt);
        return entity;
    }

    private MeetingMinutesUpsertRequest upsertReq(Long meetingId) {
        MeetingMinutesUpsertRequest request = new MeetingMinutesUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(meetingId);
        request.setMinutesTitle(" 周例会纪要 ");
        request.setMinutesContent(" 讨论了Q4计划 ");
        request.setRecordedAt(recordedAt);
        request.setChangeReason(" 初稿 ");
        return request;
    }

    private MeetingMinutesActionRequest actionReq(String reason) {
        MeetingMinutesActionRequest request = new MeetingMinutesActionRequest();
        request.setReason(reason);
        return request;
    }

    private MeetingMinutesVersion versionEntity(long id, int versionNo) {
        MeetingMinutesVersion version = new MeetingMinutesVersion();
        version.setId(id);
        version.setMinutesId(100L);
        version.setVersionNo(versionNo);
        version.setContentSnapshot("{\"versionNo\":" + versionNo + "}");
        version.setChangeReason("初稿");
        version.setOperatorId(2L);
        version.setOperatedAt(recordedAt);
        version.setCreatedAt(recordedAt);
        return version;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_trimsFieldsDefaultsRecorderGeneratesNumberAndDelegates() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingMinutes.class), any(), any(), anyString(), anyString())).thenReturn(100L);

        String result = service.create(upsertReq(10L), "key");

        assertEquals("100", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingMinutes> entityCaptor = ArgumentCaptor.forClass(MeetingMinutes.class);
        verify(txService).create(entityCaptor.capture(), eq("初稿"), eq(operator), eq("key"), anyString());
        MeetingMinutes saved = entityCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-MM000001", saved.getMinutesNo());
        assertEquals(10L, saved.getMeetingId());
        assertEquals("周例会纪要", saved.getMinutesTitle());
        assertEquals("讨论了Q4计划", saved.getMinutesContent());
        assertEquals(2L, saved.getRecorderId());
        assertEquals(recordedAt, saved.getRecordedAt());
        assertNull(saved.getStatus());
        assertNull(saved.getVersionNo());
    }

    @Test
    void create_keepsExplicitRecorderWhenProvided() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingMinutes.class), any(), any(), anyString(), anyString())).thenReturn(100L);
        MeetingMinutesUpsertRequest request = upsertReq(10L);
        request.setRecorderId(9L);
        request.setChangeReason(null);

        service.create(request, "key");

        ArgumentCaptor<MeetingMinutes> entityCaptor = ArgumentCaptor.forClass(MeetingMinutes.class);
        verify(txService).create(entityCaptor.capture(), isNull(), eq(operator), eq("key"), anyString());
        assertEquals(9L, entityCaptor.getValue().getRecorderId());
    }

    @Test
    void create_rejectsManualNumberMissingFieldsAndInvalidValues() {
        MeetingMinutesUpsertRequest manualNo = upsertReq(10L);
        manualNo.setMinutesNo("GAD-MM999999");
        assertMessage("纪要编号由系统自动生成，不允许手工指定", () -> service.create(manualNo, "key"));

        MeetingMinutesUpsertRequest noMeeting = upsertReq(null);
        assertMessage("正式会议不能为空", () -> service.create(noMeeting, "key"));

        MeetingMinutesUpsertRequest blankTitle = upsertReq(10L);
        blankTitle.setMinutesTitle("   ");
        assertMessage("纪要标题不能为空", () -> service.create(blankTitle, "key"));

        MeetingMinutesUpsertRequest longTitle = upsertReq(10L);
        longTitle.setMinutesTitle("A".repeat(256));
        assertMessage("纪要标题超长，最多 255 字符", () -> service.create(longTitle, "key"));

        MeetingMinutesUpsertRequest badRecorder = upsertReq(10L);
        badRecorder.setRecorderId(0L);
        assertMessage("记录人ID格式不正确", () -> service.create(badRecorder, "key"));

        MeetingMinutesUpsertRequest badContent = upsertReq(10L);
        badContent.setMinutesContent("X".repeat(20001));
        assertMessage("纪要正文超长，最多 20000 字符", () -> service.create(badContent, "key"));

        verifyNoInteractions(txService);
        verifyNoInteractions(numberGenerator);
    }

    @Test
    void create_rejectsCrossCompanyMeetingMissingMeetingAndBlankGeneratedNumber() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 2L));
        assertMessage("正式会议不存在或无权访问", () -> service.create(upsertReq(10L), "key"));

        when(meetingInfoMapper.selectById(11L)).thenReturn(null);
        assertMessage("正式会议不存在或无权访问", () -> service.create(upsertReq(11L), "key"));

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(numberGenerator.next(MeetingMinutesConstants.NUMBER_MINUTES, null)).thenReturn("  ");
        assertMessage("纪要编号生成失败", () -> service.create(upsertReq(10L), "key"));

        verifyNoInteractions(txService);
    }

    @Test
    void create_replaysIdempotentResultWithoutTouchingMeetingOrNumber() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(88L);

        String result = service.create(upsertReq(10L), "key");

        assertEquals("88", result);
        verifyNoInteractions(meetingInfoMapper);
        verifyNoInteractions(numberGenerator);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 修订

    @Test
    void update_editableFromDraftConfirmedPublishedKeepsRecorderAndDelegates() {
        MeetingMinutes current = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, 5L, 2);
        when(minutesMapper.selectById(100L)).thenReturn(current);
        MeetingMinutesUpsertRequest request = upsertReq(10L);
        request.setMinutesTitle(" 周例会纪要 v3 ");
        request.setMinutesContent(" 补充决议 ");
        request.setChangeReason("补充决议");

        service.update(100L, request, "key");

        ArgumentCaptor<MeetingMinutes> patchCaptor = ArgumentCaptor.forClass(MeetingMinutes.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq("补充决议"), eq(operator), eq("key"),
                anyString());
        MeetingMinutes patch = patchCaptor.getValue();
        assertEquals("周例会纪要 v3", patch.getMinutesTitle());
        assertEquals("补充决议", patch.getMinutesContent());
        assertEquals(5L, patch.getRecorderId());
        assertEquals(recordedAt, patch.getRecordedAt());
    }

    @Test
    void update_editableForPublishedAndKeepsExistingRecorderAndRecordedAtWhenOmitted() {
        MeetingMinutes current = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 7L, 3);
        when(minutesMapper.selectById(100L)).thenReturn(current);
        MeetingMinutesUpsertRequest request = upsertReq(10L);
        request.setRecordedAt(null);

        service.update(100L, request, "key");

        ArgumentCaptor<MeetingMinutes> patchCaptor = ArgumentCaptor.forClass(MeetingMinutes.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq("初稿"), eq(operator), eq("key"),
                anyString());
        assertEquals(7L, patchCaptor.getValue().getRecorderId());
        assertEquals(recordedAt, patchCaptor.getValue().getRecordedAt());
    }

    @Test
    void update_rejectsArchivedStatusMeetingChangeCrossCompanyAndManualNumber() {
        MeetingMinutes archived = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_ARCHIVED, 5L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(archived);
        assertMessage("GAD会议纪要当前状态不允许编辑：ARCHIVED", () -> service.update(100L, upsertReq(10L), "key"));

        MeetingMinutes draft = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 5L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(draft);
        assertMessage("会议纪要不允许变更所属会议", () -> service.update(100L, upsertReq(11L), "key"));

        MeetingMinutes otherCompany = minutesEntity(100L, 2L, MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 5L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(otherCompany);
        assertMessage("会议纪要不存在或无权访问", () -> service.update(100L, upsertReq(10L), "key"));

        MeetingMinutesUpsertRequest manual = upsertReq(10L);
        manual.setMinutesNo("GAD-MM000001");
        assertMessage("纪要编号由系统自动生成，不允许手工指定", () -> service.update(100L, manual, "key"));

        assertMessage("会议纪要ID不能为空", () -> service.update(0L, upsertReq(10L), "key"));
        verifyNoInteractions(txService);
    }

    @Test
    void update_replaysIdempotentResultWithoutLoadingEntity() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);

        service.update(100L, upsertReq(10L), "key");

        verifyNoInteractions(minutesMapper);
        verifyNoInteractions(txService);
    }

    @Test
    void update_rejectsNullRequestAndMissingCompany() {
        assertMessage("请求体不能为空", () -> service.update(100L, null, "key"));
        MeetingMinutesUpsertRequest noCompany = upsertReq(10L);
        noCompany.setCompanyId(null);
        assertMessage("缺少公司ID", () -> service.update(100L, noCompany, "key"));
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 确认 / 发布 / 归档

    @Test
    void confirm_enforcesRecorderSeparationAndDraftOnly() {
        MeetingMinutes draftOwnedByOperator = minutesEntity(100L, 1L,
                MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(draftOwnedByOperator);
        assertMessage("确认人不得为纪要记录人",
                () -> service.confirm(1L, 100L, actionReq("确认说明"), "key"));
        verifyNoInteractions(txService);

        setOperator(3L);
        MeetingMinutes draft = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(draft);

        service.confirm(1L, 100L, actionReq(" 确认无误 "), "key");

        verify(companyScopeResolver).assertWritable(3L, 1L);
        verify(txService).confirm(eq(draft), eq("确认无误"), eq(operator), eq("key"), anyString());
    }

    @Test
    void confirm_rejectsNonDraftStatuses() {
        for (String status : List.of(MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED,
                MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED,
                MeetingMinutesConstants.MINUTES_STATUS_ARCHIVED)) {
            setOperator(3L);
            MeetingMinutes current = minutesEntity(100L, 1L, status, 2L, 1);
            when(minutesMapper.selectById(100L)).thenReturn(current);
            assertMessage("GAD会议纪要当前状态不允许确认：" + status,
                    () -> service.confirm(1L, 100L, null, "key"));
        }
        verifyNoInteractions(txService);
    }

    @Test
    void publish_requiresConfirmedStatusAndDelegates() {
        MeetingMinutes draft = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(draft);
        assertMessage("GAD会议纪要当前状态不允许发布：DRAFT",
                () -> service.publish(1L, 100L, null, "key"));

        MeetingMinutes published = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(published);
        assertMessage("GAD会议纪要当前状态不允许发布：PUBLISHED",
                () -> service.publish(1L, 100L, null, "key"));
        verifyNoInteractions(txService);

        MeetingMinutes confirmed = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(confirmed);

        service.publish(1L, 100L, actionReq(" 发布给全员 "), "key");

        verify(txService).publish(eq(confirmed), eq("发布给全员"), eq(operator), eq("key"), anyString());
    }

    @Test
    void archive_requiresPublishedStatusAndDelegates() {
        MeetingMinutes confirmed = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(confirmed);
        assertMessage("GAD会议纪要当前状态不允许归档：CONFIRMED",
                () -> service.archive(1L, 100L, null, "key"));

        MeetingMinutes archived = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_ARCHIVED, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(archived);
        assertMessage("GAD会议纪要当前状态不允许归档：ARCHIVED",
                () -> service.archive(1L, 100L, null, "key"));
        verifyNoInteractions(txService);

        MeetingMinutes published = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 2L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(published);

        service.archive(1L, 100L, null, "key");

        verify(txService).archive(eq(published), isNull(), eq(operator), eq("key"), anyString());
    }

    @Test
    void actions_replayIdempotentResultWithoutLoadingEntityOrCallingTx() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);

        service.confirm(1L, 100L, null, "key");
        service.publish(1L, 100L, null, "key");
        service.archive(1L, 100L, null, "key");

        verifyNoInteractions(minutesMapper);
        verifyNoInteractions(txService);
    }

    @Test
    void actions_requireCompanyAndPositiveId() {
        assertMessage("缺少公司ID", () -> service.confirm(null, 100L, null, "key"));
        assertMessage("会议纪要ID不能为空", () -> service.publish(1L, null, null, "key"));
        assertMessage("会议纪要ID不能为空", () -> service.archive(1L, 0L, null, "key"));
        assertMessage("确认说明超长，最多 1000 字符",
                () -> service.confirm(1L, 100L, actionReq("A".repeat(1001)), "key"));
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_mapsVoAndIsCompanyIsolated() {
        MeetingMinutes current = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_CONFIRMED, 5L, 2);
        current.setConfirmedBy(3L);
        current.setConfirmedAt(recordedAt);
        when(minutesMapper.selectById(100L)).thenReturn(current);

        MeetingMinutesVO vo = service.detail(1L, 100L);

        assertEquals("100", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-MM000001", vo.getMinutesNo());
        assertEquals("10", vo.getMeetingId());
        assertEquals("周例会纪要", vo.getMinutesTitle());
        assertEquals("5", vo.getRecorderId());
        assertEquals("2026-12-18 10:00:00", vo.getRecordedAt());
        assertEquals(2, vo.getVersionNo());
        assertEquals("CONFIRMED", vo.getStatus());
        assertEquals("3", vo.getConfirmedBy());
        assertEquals("2026-12-18 10:00:00", vo.getConfirmedAt());
        assertNull(vo.getPublishedAt());

        assertMessage("会议纪要不存在或无权访问", () -> service.detail(2L, 100L));
        when(minutesMapper.selectById(101L)).thenReturn(null);
        assertMessage("会议纪要不存在或无权访问", () -> service.detail(1L, 101L));
    }

    @Test
    void versions_returnsHistoryDescAndFiltersByVersionNo() {
        MeetingMinutes current = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_PUBLISHED, 5L, 3);
        when(minutesMapper.selectById(100L)).thenReturn(current);
        when(versionMapper.selectList(any())).thenReturn(Arrays.asList(
                versionEntity(302L, 3), versionEntity(301L, 2), versionEntity(300L, 1)));

        List<MeetingMinutesVersionVO> history = service.versions(1L, 100L, null);

        assertEquals(3, history.size());
        assertEquals(3, history.get(0).getVersionNo());
        assertEquals("302", history.get(0).getId());
        assertEquals("100", history.get(0).getMinutesId());
        assertEquals("{\"versionNo\":3}", history.get(0).getContentSnapshot());
        assertEquals("初稿", history.get(0).getChangeReason());
        assertEquals("2", history.get(0).getOperatorId());
        assertEquals("2026-12-18 10:00:00", history.get(0).getOperatedAt());
        assertEquals("2026-12-18 10:00:00", history.get(0).getCreatedAt());
        assertEquals(1, history.get(2).getVersionNo());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<MeetingMinutesVersion>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(versionMapper).selectList(wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        List<Object> params = Arrays.asList(wrapperCaptor.getValue().getParamNameValuePairs().values().toArray());
        assertTrue(params.contains(100L));
        assertTrue(sqlSegment.contains("ORDER BY"));

        when(versionMapper.selectList(any())).thenReturn(List.of(versionEntity(301L, 2)));
        List<MeetingMinutesVersionVO> single = service.versions(1L, 100L, 2);
        assertEquals(1, single.size());
        assertEquals(2, single.get(0).getVersionNo());
    }

    @Test
    void versions_rejectsInvalidVersionNoAndCrossCompanyMinutes() {
        MeetingMinutes current = minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 5L, 1);
        when(minutesMapper.selectById(100L)).thenReturn(current);
        assertMessage("版本号必须大于 0", () -> service.versions(1L, 100L, 0));

        assertMessage("会议纪要不存在或无权访问", () -> service.versions(2L, 100L, null));
        verify(versionMapper, never()).selectList(any());

        when(versionMapper.selectList(any())).thenReturn(null);
        assertTrue(service.versions(1L, 100L, null).isEmpty());
    }

    @Test
    void page_isolatesCompanyValidatesStatusAndReturnsEmptyOnNullSource() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        MeetingMinutesQuery noCompany = new MeetingMinutesQuery();
        assertMessage("缺少公司ID", () -> service.page(noCompany));

        MeetingMinutesQuery badStatus = new MeetingMinutesQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("bad");
        assertMessage("纪要状态不正确：BAD", () -> service.page(badStatus));

        MeetingMinutesQuery badMeeting = new MeetingMinutesQuery();
        badMeeting.setCompanyId(1L);
        badMeeting.setMeetingId(0L);
        assertMessage("正式会议ID格式不正确", () -> service.page(badMeeting));

        MeetingMinutesQuery query = new MeetingMinutesQuery();
        query.setCompanyId(1L);
        query.setStatus("draft");
        query.setMeetingId(10L);
        query.setRecorderId(5L);
        query.setKeyword(" 周例会 ");
        query.setPageNum(2L);
        query.setPageSize(20L);
        Page<MeetingMinutes> source = new Page<>(2, 20, 1);
        source.setRecords(List.of(minutesEntity(100L, 1L, MeetingMinutesConstants.MINUTES_STATUS_DRAFT, 5L, 1)));
        when(minutesMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("100", result.getRecords().get(0).getId());
        assertEquals("GAD-MM000001", result.getRecords().get(0).getMinutesNo());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<MeetingMinutes>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(minutesMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        List<Object> params = Arrays.asList(wrapperCaptor.getValue().getParamNameValuePairs().values().toArray());
        assertTrue(params.contains(1L));
        assertTrue(params.contains(10L));
        assertTrue(params.contains(5L));
        assertTrue(params.contains("DRAFT"));
        assertTrue(sqlSegment.contains("LIKE"));

        when(minutesMapper.selectPage(any(Page.class), any())).thenReturn(null);
        MeetingMinutesQuery emptyQuery = new MeetingMinutesQuery();
        emptyQuery.setCompanyId(1L);
        var empty = service.page(emptyQuery);
        assertEquals(0, empty.getTotal());
        assertNotNull(empty.getRecords());
        assertTrue(empty.getRecords().isEmpty());
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable executable) {
        ServiceException ex = assertThrows(ServiceException.class, executable);
        assertEquals(expected, ex.getMessage());
    }
}
