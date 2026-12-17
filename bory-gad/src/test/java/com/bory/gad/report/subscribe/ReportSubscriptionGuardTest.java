package com.bory.gad.report.subscribe;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.subscribe.constants.ReportSubscribeConstants;
import com.bory.gad.report.subscribe.domain.ReportSubscription;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionQuery;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionStatusRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionUpsertRequest;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionMapper;
import com.bory.gad.report.subscribe.service.impl.ReportSubscriptionServiceImpl;
import com.bory.gad.report.subscribe.service.impl.ReportSubscriptionTxService;
import com.bory.gad.report.subscribe.vo.ReportSubscriptionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表订阅守卫（GAD-11 批次9B）：
 * subscription_no 系统发号拒绝手工填写；仅允许为本人创建/修改/变更状态，列表与详情仅订阅人本人可见；
 * 报表须同公司且未归档；schedule_type DAILY/WEEKLY/MONTHLY/QUARTERLY，delivery_channel IN_APP/EMAIL/OTHER；
 * 状态机 ACTIVE↔PAUSED、ACTIVE/PAUSED→CANCELLED，CANCELLED 终态；仅 ACTIVE/PAUSED 可编辑；
 * 行锁+CAS+审计+幂等；不物理删除。
 */
class ReportSubscriptionGuardTest extends ReportSubscribeGuardTestBase {

    private static final String BIZ = ReportSubscribeConstants.BIZ_SUBSCRIPTION;

    private ReportSubscriptionMapper subscriptionMapper;
    private ReportDefinitionMapper definitionMapper;
    private BusinessNumberGenerator numberGenerator;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportSubscriptionServiceImpl service;

    @BeforeEach
    void setUp() {
        subscriptionMapper = mock(ReportSubscriptionMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportSubscriptionTxService tx = new ReportSubscriptionTxService(subscriptionMapper,
                numberGenerator, auditTrail, idempotencyGuard);
        service = new ReportSubscriptionServiceImpl(tx, subscriptionMapper, definitionMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(eq(ReportSubscribeConstants.NUMBER_SUBSCRIPTION), isNull()))
                .thenReturn("GAD-RSUB000001");
        when(subscriptionMapper.update(isNull(), any())).thenReturn(1);
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, "ACTIVE"));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDefinition definition(long companyId, String status) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(3001L);
        definition.setCompanyId(companyId);
        definition.setVersion(1);
        definition.setReportStatus(status);
        return definition;
    }

    private static ReportSubscriptionUpsertRequest createRequest() {
        ReportSubscriptionUpsertRequest request = new ReportSubscriptionUpsertRequest();
        request.setCompanyId(1L);
        request.setReportId(3001L);
        request.setSubscriptionName("每周销售周报");
        request.setScheduleType("weekly");
        request.setDeliveryChannel("email");
        request.setExportFormat("pdf");
        request.setParameterConfig("{\"week\":1}");
        request.setNextDeliveryAt(LocalDateTime.of(2026, 2, 2, 9, 0));
        return request;
    }

    private static ReportSubscription subscription(long id, long companyId, long subscriberUserId,
                                                   String status) {
        ReportSubscription subscription = new ReportSubscription();
        subscription.setId(id);
        subscription.setCompanyId(companyId);
        subscription.setSubscriptionNo("GAD-RSUB000001");
        subscription.setReportId(3001L);
        subscription.setSubscriberUserId(subscriberUserId);
        subscription.setSubscriptionName("每周销售周报");
        subscription.setScheduleType("WEEKLY");
        subscription.setDeliveryChannel("EMAIL");
        subscription.setExportFormat("PDF");
        subscription.setSubscriptionStatus(status);
        subscription.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        subscription.setUpdatedAt(LocalDateTime.of(2026, 1, 31, 10, 0));
        return subscription;
    }

    private static ReportSubscriptionStatusRequest statusRequest(String status) {
        ReportSubscriptionStatusRequest request = new ReportSubscriptionStatusRequest();
        request.setCompanyId(1L);
        request.setStatus(status);
        return request;
    }

    @Test
    void create_defaultsOwnerActiveWithNumberAuditAndRecord() {
        when(subscriptionMapper.insert(any(ReportSubscription.class))).thenAnswer(invocation -> {
            ReportSubscription entity = invocation.getArgument(0);
            entity.setId(9501L);
            return 1;
        });
        String id = service.create(createRequest(), "k");
        assertEquals("9501", id);
        ArgumentCaptor<ReportSubscription> captor =
                ArgumentCaptor.forClass(ReportSubscription.class);
        verify(subscriptionMapper).insert(captor.capture());
        ReportSubscription saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RSUB000001", saved.getSubscriptionNo());
        assertEquals(2L, saved.getSubscriberUserId());
        assertEquals(3001L, saved.getReportId());
        assertEquals("WEEKLY", saved.getScheduleType());
        assertEquals("EMAIL", saved.getDeliveryChannel());
        assertEquals("PDF", saved.getExportFormat());
        assertEquals("{\"week\":1}", saved.getParameterConfig());
        assertEquals("ACTIVE", saved.getSubscriptionStatus());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(numberGenerator).next(ReportSubscribeConstants.NUMBER_SUBSCRIPTION, null);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9501L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("ACTIVE"), eq(ReportSubscribeConstants.ACTION_CREATE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9501L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsManualSubscriptionNo() {
        ReportSubscriptionUpsertRequest request = createRequest();
        request.setSubscriptionNo("GAD-RSUB999999");
        assertMessage("订阅编号由系统生成，不允许手工填写", () -> service.create(request, "k"));
        verify(subscriptionMapper, never()).insert(any(ReportSubscription.class));
    }

    @Test
    void create_rejectsOtherSubscriber() {
        ReportSubscriptionUpsertRequest request = createRequest();
        request.setSubscriberUserId(9L);
        assertMessage("仅允许为本人创建订阅", () -> service.create(request, "k"));
        verify(subscriptionMapper, never()).insert(any(ReportSubscription.class));
    }

    @Test
    void create_rejectsMissingForeignOrArchivedReport() {
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        when(definitionMapper.selectById(3001L)).thenReturn(definition(2L, "ACTIVE"));
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, "ARCHIVED"));
        assertMessage("已归档(ARCHIVED)的报表不允许订阅", () -> service.create(createRequest(), "k"));
        verify(subscriptionMapper, never()).insert(any(ReportSubscription.class));
    }

    @Test
    void create_validatesEnumsJsonAndName() {
        ReportSubscriptionUpsertRequest badSchedule = createRequest();
        badSchedule.setScheduleType("YEARLY");
        assertMessage("订阅周期不正确：YEARLY", () -> service.create(badSchedule, "k"));

        ReportSubscriptionUpsertRequest badChannel = createRequest();
        badChannel.setDeliveryChannel("SMS");
        assertMessage("发送渠道不正确：SMS", () -> service.create(badChannel, "k"));

        ReportSubscriptionUpsertRequest badFormat = createRequest();
        badFormat.setExportFormat("DOC");
        assertMessage("导出格式不正确：DOC", () -> service.create(badFormat, "k"));

        ReportSubscriptionUpsertRequest badJson = createRequest();
        badJson.setParameterConfig("{bad");
        assertMessage("订阅查询参数必须是合法的 JSON", () -> service.create(badJson, "k"));

        ReportSubscriptionUpsertRequest longName = createRequest();
        longName.setSubscriptionName("n".repeat(ReportSubscribeConstants.NAME_MAX_LEN + 1));
        assertMessage("订阅名称超长，最多 " + ReportSubscribeConstants.NAME_MAX_LEN + " 字符",
                () -> service.create(longName, "k"));

        ReportSubscriptionUpsertRequest missingReport = createRequest();
        missingReport.setReportId(null);
        assertMessage("报表ID不能为空", () -> service.create(missingReport, "k"));
        verify(subscriptionMapper, never()).insert(any(ReportSubscription.class));
    }

    @Test
    void create_replaysAndTranslatesDuplicateKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(888L);
        assertEquals("888", service.create(createRequest(), "k"));
        verify(subscriptionMapper, never()).insert(any(ReportSubscription.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(subscriptionMapper.insert(any(ReportSubscription.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertMessage("订阅编号已存在", () -> service.create(createRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void update_rejectsManualNoOtherSubscriberCrossCompanyAndCancelled() {
        ReportSubscriptionUpsertRequest manual = createRequest();
        manual.setSubscriptionNo("X");
        assertMessage("订阅编号由系统生成，不允许手工填写", () -> service.update(9501L, manual, "k"));

        ReportSubscriptionUpsertRequest other = createRequest();
        other.setSubscriberUserId(9L);
        assertMessage("仅订阅人本人可修改订阅", () -> service.update(9501L, other, "k"));

        when(subscriptionMapper.selectById(9501L))
                .thenReturn(subscription(9501L, 2L, 2L, "ACTIVE"));
        assertMessage("报表订阅不存在或无权访问",
                () -> service.update(9501L, createRequest(), "k"));

        when(subscriptionMapper.selectById(9501L))
                .thenReturn(subscription(9501L, 1L, 9L, "ACTIVE"));
        assertMessage("仅订阅人本人可修改订阅",
                () -> service.update(9501L, createRequest(), "k"));

        when(subscriptionMapper.selectById(9501L))
                .thenReturn(subscription(9501L, 1L, 2L, "CANCELLED"));
        assertMessage("已取消(CANCELLED)的订阅不允许编辑",
                () -> service.update(9501L, createRequest(), "k"));
        verify(subscriptionMapper, never()).update(isNull(), any());
    }

    @Test
    void update_editsActiveOrPausedWithAuditAndCasGuard() {
        ReportSubscription active = subscription(9501L, 1L, 2L, "ACTIVE");
        when(subscriptionMapper.selectById(9501L)).thenReturn(active);
        when(subscriptionMapper.lockById(9501L)).thenReturn(active);
        ReportSubscriptionUpsertRequest request = createRequest();
        request.setSubscriptionName("新订阅名");
        request.setDeliveryChannel("in_app");
        service.update(9501L, request, "k");
        verify(subscriptionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9501L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("ACTIVE"), eq(ReportSubscribeConstants.ACTION_UPDATE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9501L), eq(1L), eq(2L));

        ReportSubscription paused = subscription(9502L, 1L, 2L, "PAUSED");
        when(subscriptionMapper.selectById(9502L)).thenReturn(paused);
        when(subscriptionMapper.lockById(9502L)).thenReturn(paused);
        service.update(9502L, createRequest(), "k");

        when(subscriptionMapper.lockById(9501L)).thenReturn(active);
        when(subscriptionMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表订阅已被他人修改或删除，请刷新后重试",
                () -> service.update(9501L, createRequest(), "k"));
    }

    @Test
    void changeStatus_transitionsActivePausedCancelledWithAudit() {
        ReportSubscription active = subscription(9501L, 1L, 2L, "ACTIVE");
        when(subscriptionMapper.selectById(9501L)).thenReturn(active);
        when(subscriptionMapper.lockById(9501L)).thenReturn(active);
        service.changeStatus(1L, 9501L, statusRequest("paused"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9501L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("PAUSED"), eq(ReportSubscribeConstants.ACTION_STATUS),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9501L), eq(1L), eq(2L));

        ReportSubscription paused = subscription(9502L, 1L, 2L, "PAUSED");
        when(subscriptionMapper.selectById(9502L)).thenReturn(paused);
        when(subscriptionMapper.lockById(9502L)).thenReturn(paused);
        service.changeStatus(1L, 9502L, statusRequest("ACTIVE"), "k");
        service.changeStatus(1L, 9502L, statusRequest("CANCELLED"), "k");
    }

    @Test
    void changeStatus_rejectsSameStateIllegalTransitionAndBadStatus() {
        when(subscriptionMapper.selectById(9501L))
                .thenReturn(subscription(9501L, 1L, 2L, "ACTIVE"));
        assertMessage("订阅当前已处于 ACTIVE 状态，无需重复操作",
                () -> service.changeStatus(1L, 9501L, statusRequest("ACTIVE"), "k"));

        when(subscriptionMapper.selectById(9501L))
                .thenReturn(subscription(9501L, 1L, 2L, "CANCELLED"));
        assertMessage("订阅状态不允许从 CANCELLED 变更为 ACTIVE",
                () -> service.changeStatus(1L, 9501L, statusRequest("ACTIVE"), "k"));

        assertMessage("目标状态不正确：STOPPED",
                () -> service.changeStatus(1L, 9501L, statusRequest("STOPPED"), "k"));
        verify(subscriptionMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_rejectsNonOwnerAndCasConflict() {
        when(subscriptionMapper.selectById(9501L))
                .thenReturn(subscription(9501L, 1L, 9L, "ACTIVE"));
        assertMessage("仅订阅人本人可操作订阅",
                () -> service.changeStatus(1L, 9501L, statusRequest("PAUSED"), "k"));

        ReportSubscription active = subscription(9501L, 1L, 2L, "ACTIVE");
        when(subscriptionMapper.selectById(9501L)).thenReturn(active);
        when(subscriptionMapper.lockById(9501L)).thenReturn(active);
        when(subscriptionMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表订阅已被他人修改或删除，请刷新后重试",
                () -> service.changeStatus(1L, 9501L, statusRequest("PAUSED"), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void detail_isOwnerOnlyAndCompanyIsolated() {
        ReportSubscription own = subscription(9501L, 1L, 2L, "ACTIVE");
        own.setNextDeliveryAt(LocalDateTime.of(2026, 2, 2, 9, 0));
        own.setLastDeliveryAt(LocalDateTime.of(2026, 1, 26, 9, 0));
        when(subscriptionMapper.selectById(9501L)).thenReturn(own);
        ReportSubscriptionVO vo = service.detail(1L, 9501L);
        assertEquals("9501", vo.getId());
        assertEquals("GAD-RSUB000001", vo.getSubscriptionNo());
        assertEquals("2", vo.getSubscriberUserId());
        assertEquals("WEEKLY", vo.getScheduleType());
        assertEquals("EMAIL", vo.getDeliveryChannel());
        assertEquals("ACTIVE", vo.getSubscriptionStatus());

        when(subscriptionMapper.selectById(9502L))
                .thenReturn(subscription(9502L, 1L, 9L, "ACTIVE"));
        assertMessage("仅订阅人本人可操作订阅", () -> service.detail(1L, 9502L));

        when(subscriptionMapper.selectById(9503L))
                .thenReturn(subscription(9503L, 2L, 2L, "ACTIVE"));
        assertMessage("报表订阅不存在或无权访问", () -> service.detail(1L, 9503L));

        when(subscriptionMapper.selectById(9504L)).thenReturn(null);
        assertMessage("报表订阅不存在或无权访问", () -> service.detail(1L, 9504L));
    }

    @Test
    void page_validatesFiltersHandlesNullSourceAndMapsRecords() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        ReportSubscriptionQuery badSchedule = new ReportSubscriptionQuery();
        badSchedule.setCompanyId(1L);
        badSchedule.setScheduleType("YEARLY");
        assertMessage("订阅周期不正确：YEARLY", () -> service.page(badSchedule));
        ReportSubscriptionQuery badStatus = new ReportSubscriptionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setSubscriptionStatus("STOPPED");
        assertMessage("订阅状态不正确：STOPPED", () -> service.page(badStatus));
        ReportSubscriptionQuery badChannel = new ReportSubscriptionQuery();
        badChannel.setCompanyId(1L);
        badChannel.setDeliveryChannel("SMS");
        assertMessage("发送渠道不正确：SMS", () -> service.page(badChannel));

        when(subscriptionMapper.selectPage(any(), any())).thenReturn(null);
        ReportSubscriptionQuery empty = new ReportSubscriptionQuery();
        empty.setCompanyId(1L);
        assertEquals(0L, service.page(empty).getTotal());

        Page<ReportSubscription> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(subscription(9501L, 1L, 2L, "ACTIVE")));
        when(subscriptionMapper.selectPage(any(), any())).thenReturn(page);
        ReportSubscriptionQuery query = new ReportSubscriptionQuery();
        query.setCompanyId(1L);
        query.setSubscriptionStatus("active");
        query.setKeyword("周报");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9501", result.getRecords().get(0).getId());
        verify(subscriptionMapper, org.mockito.Mockito.times(2)).selectPage(any(), any());
    }

    @Test
    void actions_enforceCompanyResolutionWritableAndReplay() {
        ReportSubscriptionStatusRequest mismatch = statusRequest("PAUSED");
        mismatch.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.changeStatus(1L, 9501L, mismatch, "k"));
        ReportSubscriptionStatusRequest noCompany = new ReportSubscriptionStatusRequest();
        noCompany.setStatus("PAUSED");
        assertMessage("缺少公司ID", () -> service.changeStatus(null, 9501L, noCompany, "k"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(1L);
        service.changeStatus(1L, 9501L, statusRequest("PAUSED"), "k");
        verify(subscriptionMapper, never()).selectById(any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        ReportSubscription active = subscription(9501L, 1L, 2L, "ACTIVE");
        when(subscriptionMapper.selectById(9501L)).thenReturn(active);
        when(subscriptionMapper.lockById(9501L)).thenReturn(active);
        org.mockito.Mockito.clearInvocations(companyScopeResolver);
        service.changeStatus(1L, 9501L, statusRequest("PAUSED"), "k");
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void constants_scheduleTypesStatusesAndTransitions() {
        assertEquals(4, ReportSubscribeConstants.SUBSCRIPTION_SCHEDULE_TYPE_SET.size());
        assertTrue(ReportSubscribeConstants.SUBSCRIPTION_SCHEDULE_TYPE_SET.containsAll(
                List.of("DAILY", "WEEKLY", "MONTHLY", "QUARTERLY")));
        assertFalse(ReportSubscribeConstants.SUBSCRIPTION_SCHEDULE_TYPE_SET.contains("YEARLY"));
        assertEquals(3, ReportSubscribeConstants.SUBSCRIPTION_STATUSES.size());
        assertTrue(ReportSubscribeConstants.canSubscriptionTransit("ACTIVE", "CANCELLED"));
        assertTrue(ReportSubscribeConstants.canSubscriptionTransit("PAUSED", "CANCELLED"));
        assertTrue(ReportSubscribeConstants.canSubscriptionTransit("PAUSED", "ACTIVE"));
        assertFalse(ReportSubscribeConstants.canSubscriptionTransit("CANCELLED", "ACTIVE"));
        assertFalse(ReportSubscribeConstants.canSubscriptionTransit("ACTIVE", "ACTIVE"));
        assertTrue(ReportSubscribeConstants.SUBSCRIPTION_MUTABLE_STATUSES.contains("PAUSED"));
        assertFalse(ReportSubscribeConstants.SUBSCRIPTION_MUTABLE_STATUSES.contains("CANCELLED"));
    }
}
