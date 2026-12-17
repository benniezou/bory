package com.bory.gad.resource.usage;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceBooking;
import com.bory.gad.resource.usage.dto.ResourceBookingActionRequest;
import com.bory.gad.resource.usage.dto.ResourceBookingQuery;
import com.bory.gad.resource.usage.dto.ResourceBookingUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceBookingMapper;
import com.bory.gad.resource.usage.service.impl.ResourceBookingServiceImpl;
import com.bory.gad.resource.usage.service.impl.ResourceBookingTxService;
import com.bory.gad.resource.usage.vo.ResourceBookingVO;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 共享资源预约守卫：建单校验（共享资源/时段/数量/使用人数）、单号生成与幂等重放、
 * 草稿独占修改、申请人提交、确认角色分离与时段冲突校验、驳回/取消必填原因、
 * 签到/签退/爽约状态前置校验。
 */
class ResourceBookingGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_BOOKING;

    private ResourceBookingTxService txService;

    private ResourceBookingMapper bookingMapper;

    private ResourceArchiveMapper archiveMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceBookingServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceBookingTxService.class);
        bookingMapper = mock(ResourceBookingMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceBookingServiceImpl(txService, bookingMapper, archiveMapper, numberGenerator,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceBooking booking(long id, long companyId, String status) {
        ResourceBooking booking = new ResourceBooking();
        booking.setId(id);
        booking.setCompanyId(companyId);
        booking.setBookingNo("GAD-RB-000001");
        booking.setResourceId(10L);
        booking.setApplicantId(5L);
        booking.setApplicantDeptId(3L);
        booking.setBookingPurpose("会议室使用");
        booking.setStartAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        booking.setEndAt(LocalDateTime.of(2026, 12, 20, 11, 0));
        booking.setBookingQty(new BigDecimal("2"));
        booking.setAttendeeCount(10);
        booking.setRuleVersion(1);
        booking.setStatus(status);
        return booking;
    }

    private ResourceArchive sharedResource(long id, long companyId, String status) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setResourceName("共享会议室");
        resource.setManagementMode(ResourceArchiveConstants.MODE_SHARED);
        resource.setStatus(status);
        return resource;
    }

    private ResourceBookingUpsertRequest createRequest() {
        ResourceBookingUpsertRequest request = new ResourceBookingUpsertRequest();
        request.setCompanyId(1L);
        request.setResourceId(10L);
        request.setApplicantDeptId(3L);
        request.setBookingPurpose(" 会议室使用 ");
        request.setStartAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        request.setEndAt(LocalDateTime.of(2026, 12, 20, 11, 0));
        request.setBookingQty(new BigDecimal("2"));
        request.setAttendeeCount(10);
        request.setRuleVersion(1);
        return request;
    }

    private ResourceBookingActionRequest actionRequest(String reason) {
        ResourceBookingActionRequest request = new ResourceBookingActionRequest();
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ResourceBookingQuery query = new ResourceBookingQuery();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(bookingMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceBookingQuery query = new ResourceBookingQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setStatus("submitted");
        query.setApplicantId(5L);
        query.setKeyword(" GAD-RB ");
        Page<ResourceBooking> source = new Page<>(1, 10);
        source.setTotal(1);
        ResourceBooking booking = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        booking.setSubmittedAt(LocalDateTime.of(2026, 12, 18, 10, 30));
        booking.setConfirmedBy(6L);
        booking.setConfirmedAt(LocalDateTime.of(2026, 12, 18, 11, 0));
        booking.setCheckedInAt(LocalDateTime.of(2026, 12, 20, 9, 5));
        booking.setCheckedOutAt(LocalDateTime.of(2026, 12, 20, 10, 55));
        booking.setCancelReason("原因");
        booking.setCreatedAt(LocalDateTime.of(2026, 12, 17, 8, 0));
        booking.setUpdatedAt(LocalDateTime.of(2026, 12, 18, 11, 0));
        source.setRecords(List.of(booking));
        when(bookingMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceBookingVO vo = result.getRecords().get(0);
        assertEquals("300", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RB-000001", vo.getBookingNo());
        assertEquals("10", vo.getResourceId());
        assertEquals("5", vo.getApplicantId());
        assertEquals("3", vo.getApplicantDeptId());
        assertEquals("会议室使用", vo.getBookingPurpose());
        assertEquals("2026-12-20 09:00:00", vo.getStartAt());
        assertEquals("2026-12-20 11:00:00", vo.getEndAt());
        assertEquals("2", vo.getBookingQty());
        assertEquals(10, vo.getAttendeeCount());
        assertEquals("SUBMITTED", vo.getStatus());
        assertEquals("2026-12-18 10:30:00", vo.getSubmittedAt());
        assertEquals("6", vo.getConfirmedBy());
        assertEquals("2026-12-18 11:00:00", vo.getConfirmedAt());
        assertEquals("2026-12-20 09:05:00", vo.getCheckedInAt());
        assertEquals("2026-12-20 10:55:00", vo.getCheckedOutAt());
        assertEquals("原因", vo.getCancelReason());
        assertEquals(1, vo.getRuleVersion());
        assertEquals("2026-12-17 08:00:00", vo.getCreatedAt());
        assertEquals("2026-12-18 11:00:00", vo.getUpdatedAt());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceBookingQuery query = new ResourceBookingQuery();
        query.setCompanyId(1L);
        when(bookingMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 2L, UsageConstants.BOOKING_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 300L));

        assertTrue(ex.getMessage().contains("预约单不存在或无权访问"));
    }

    @Test
    void detail_returnsMappedVO() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT));

        ResourceBookingVO detail = service.detail(1L, 300L);

        assertEquals("300", detail.getId());
        assertEquals("GAD-RB-000001", detail.getBookingNo());
        assertEquals("DRAFT", detail.getStatus());
        assertNull(detail.getSubmittedAt());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsMissingResourceId() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setResourceId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预约资源ID不能为空"));
    }

    @Test
    void create_rejectsBlankPurpose() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setBookingPurpose("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预约用途不能为空"));
    }

    @Test
    void create_rejectsMissingStartAt() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setStartAt(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预约开始时间不能为空"));
    }

    @Test
    void create_rejectsMissingEndAt() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setEndAt(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预约结束时间不能为空"));
    }

    @Test
    void create_rejectsEndNotAfterStart() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setEndAt(request.getStartAt());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预约结束时间必须晚于开始时间"));
    }

    @Test
    void create_rejectsNonPositiveQty() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setBookingQty(BigDecimal.ZERO);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预约数量必须大于 0"));
    }

    @Test
    void create_rejectsNegativeAttendeeCount() {
        ResourceBookingUpsertRequest request = createRequest();
        request.setAttendeeCount(-1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("使用人数不能为负数"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("预约资源不存在或无权访问"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsNonSharedResource() {
        ResourceArchive resource = sharedResource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE);
        resource.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        when(archiveMapper.selectById(10L)).thenReturn(resource);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("仅共享资源可预约"));
    }

    @Test
    void create_rejectsBlockedResource() {
        when(archiveMapper.selectById(10L)).thenReturn(
                sharedResource(10L, 1L, ResourceArchiveConstants.STATUS_SCRAPPED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许预约：SCRAPPED"));
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(
                sharedResource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_BOOKING, null)).thenReturn(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("预约单号生成失败"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNumberAndPersistsDraft() {
        when(archiveMapper.selectById(10L)).thenReturn(
                sharedResource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_BOOKING, null)).thenReturn("GAD-RB-000001");
        when(txService.create(any(), any(), anyString(), anyString())).thenReturn(300L);

        String id = service.create(createRequest(), "k");

        assertEquals("300", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceBooking> captor = ArgumentCaptor.forClass(ResourceBooking.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ResourceBooking saved = captor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RB-000001", saved.getBookingNo());
        assertEquals(10L, saved.getResourceId());
        assertEquals(2L, saved.getApplicantId());
        assertEquals(3L, saved.getApplicantDeptId());
        assertEquals("会议室使用", saved.getBookingPurpose());
        assertEquals(LocalDateTime.of(2026, 12, 20, 9, 0), saved.getStartAt());
        assertEquals(LocalDateTime.of(2026, 12, 20, 11, 0), saved.getEndAt());
        assertEquals(new BigDecimal("2"), saved.getBookingQty());
        assertEquals(10, saved.getAttendeeCount());
        assertEquals(UsageConstants.BOOKING_STATUS_DRAFT, saved.getStatus());
        assertEquals(1, saved.getRuleVersion());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        String id = service.create(createRequest(), "k");

        assertEquals("300", id);
        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsNonDraftStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(
                booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(300L, createRequest(), "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的预约允许修改，当前状态：SUBMITTED"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_updatesDraftBooking() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        when(bookingMapper.selectById(300L)).thenReturn(current);
        when(archiveMapper.selectById(10L)).thenReturn(
                sharedResource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        ResourceBookingUpsertRequest request = createRequest();
        request.setBookingPurpose("新用途");

        service.update(300L, request, "k");

        ArgumentCaptor<ResourceBooking> patchCaptor = ArgumentCaptor.forClass(ResourceBooking.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(300L, patchCaptor.getValue().getId());
        assertEquals("新用途", patchCaptor.getValue().getBookingPurpose());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.update(300L, createRequest(), "k");

        verify(bookingMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 提交

    @Test
    void submit_rejectsNonDraftStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(
                booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的预约允许提交，当前状态：CONFIRMED"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_rejectsNonApplicant() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅申请人可提交预约"));
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    @Test
    void submit_succeedsForApplicant() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        current.setApplicantId(2L);
        when(bookingMapper.selectById(300L)).thenReturn(current);

        service.submit(1L, 300L, "k");

        verify(txService).submit(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void submit_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.submit(1L, 300L, "k");

        verify(bookingMapper, never()).selectById(any());
        verify(txService, never()).submit(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 确认 / 驳回

    @Test
    void confirm_rejectsNonSubmittedStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的预约允许确认，当前状态：DRAFT"));
        verify(bookingMapper, never()).selectCount(any());
    }

    @Test
    void confirm_rejectsApplicantSelfConfirm() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        current.setApplicantId(2L);
        when(bookingMapper.selectById(300L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("确认人不得为申请人"));
        verify(txService, never()).confirm(any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_rejectsTimeConflict() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        when(bookingMapper.selectById(300L)).thenReturn(current);
        when(bookingMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("预约时段冲突"));
        verify(txService, never()).confirm(any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_succeedsWhenNoConflict() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        when(bookingMapper.selectById(300L)).thenReturn(current);
        when(bookingMapper.selectCount(any())).thenReturn(0L);

        service.confirm(1L, 300L, "k");

        verify(bookingMapper).selectCount(any());
        verify(txService).confirm(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void confirm_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.confirm(1L, 300L, "k");

        verify(bookingMapper, never()).selectById(any());
        verify(txService, never()).confirm(any(), any(), anyString(), anyString());
    }

    @Test
    void reject_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void reject_rejectsBlankReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 300L, actionRequest("  "), "k"));
        assertTrue(ex.getMessage().contains("驳回原因不能为空"));
    }

    @Test
    void reject_rejectsNonSubmittedStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 300L, actionRequest("资料不全"), "k"));

        assertTrue(ex.getMessage().contains("仅已提交状态的预约允许驳回，当前状态：DRAFT"));
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void reject_usesChangeReasonFirstAndSucceeds() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        when(bookingMapper.selectById(300L)).thenReturn(current);
        ResourceBookingActionRequest request = actionRequest("备用原因");
        request.setChangeReason(" 时段不可用 ");

        service.reject(1L, 300L, request, "k");

        verify(txService).reject(eq(current), eq("时段不可用"), eq(operator), eq("k"), anyString());
    }

    @Test
    void reject_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.reject(1L, 300L, actionRequest("资料不全"), "k");

        verify(bookingMapper, never()).selectById(any());
        verify(txService, never()).reject(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 签到 / 签退 / 爽约 / 取消

    @Test
    void checkin_rejectsNonConfirmedStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.checkin(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅已确认状态的预约允许签到，当前状态：SUBMITTED"));
        verify(txService, never()).checkin(any(), any(), anyString(), anyString());
    }

    @Test
    void checkin_succeedsForConfirmed() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED);
        when(bookingMapper.selectById(300L)).thenReturn(current);

        service.checkin(1L, 300L, "k");

        verify(txService).checkin(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void checkout_rejectsNonInUseStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.checkout(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅使用中的预约允许签退，当前状态：CONFIRMED"));
        verify(txService, never()).checkout(any(), any(), anyString(), anyString());
    }

    @Test
    void checkout_succeedsForInUse() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_IN_USE);
        when(bookingMapper.selectById(300L)).thenReturn(current);

        service.checkout(1L, 300L, "k");

        verify(txService).checkout(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void cancel_rejectsMissingReason() {
        ResourceBookingActionRequest request = actionRequest("  ");
        request.setCancelReason(" ");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, request, "k"));

        assertTrue(ex.getMessage().contains("取消原因不能为空"));
    }

    @Test
    void cancel_rejectsNonCancellableStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_IN_USE));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 300L, actionRequest("不需要了"), "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消预约：IN_USE"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_usesCancelReasonAndSucceeds() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED);
        when(bookingMapper.selectById(300L)).thenReturn(current);
        ResourceBookingActionRequest request = actionRequest("备用原因");
        request.setCancelReason(" 计划变更 ");

        service.cancel(1L, 300L, request, "k");

        verify(txService).cancel(eq(current), eq("计划变更"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(300L);

        service.cancel(1L, 300L, actionRequest("不需要了"), "k");

        verify(bookingMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void noshow_rejectsNonConfirmedStatus() {
        when(bookingMapper.selectById(300L)).thenReturn(booking(300L, 1L, UsageConstants.BOOKING_STATUS_IN_USE));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.noshow(1L, 300L, "k"));

        assertTrue(ex.getMessage().contains("仅已确认状态的预约允许标记爽约，当前状态：IN_USE"));
        verify(txService, never()).noshow(any(), any(), anyString(), anyString());
    }

    @Test
    void noshow_succeedsForConfirmed() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED);
        when(bookingMapper.selectById(300L)).thenReturn(current);

        service.noshow(1L, 300L, "k");

        verify(txService).noshow(eq(current), eq(operator), eq("k"), anyString());
        verify(companyScopeResolver, times(2)).assertWritable(2L, 1L);
    }
}
