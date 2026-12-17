package com.bory.gad.report.subscribe;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.subscribe.constants.ReportSubscribeConstants;
import com.bory.gad.report.subscribe.domain.ReportSubscription;
import com.bory.gad.report.subscribe.domain.ReportSubscriptionDelivery;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryActionRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryCreateRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryQuery;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionDeliveryMapper;
import com.bory.gad.report.subscribe.mapper.ReportSubscriptionMapper;
import com.bory.gad.report.subscribe.service.impl.ReportSubscriptionDeliveryServiceImpl;
import com.bory.gad.report.subscribe.service.impl.ReportSubscriptionDeliveryTxService;
import com.bory.gad.report.subscribe.vo.ReportSubscriptionDeliveryVO;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表订阅发送记录守卫（GAD-11 批次9B）：
 * delivery_no 系统发号拒绝手工填写；创建与每次实际发送（含事务内锁定后）重新验证订阅授权
 * （同公司、ACTIVE、订阅人为当前操作人、渠道一致，12.7 第7条）；
 * 状态机 PENDING→SENDING→SUCCESS/FAILED、FAILED→SENDING 重试、SUCCESS 终态；
 * 完成发送同事务 CAS 回写订阅 last_delivery_at；仅订阅人本人可查询/操作；行锁+CAS+审计+幂等；不物理删除。
 */
class ReportSubscriptionDeliveryGuardTest extends ReportSubscribeGuardTestBase {

    private static final String BIZ = ReportSubscribeConstants.BIZ_SUBSCRIPTION_DELIVERY;

    private ReportSubscriptionDeliveryMapper deliveryMapper;
    private ReportSubscriptionMapper subscriptionMapper;
    private ReportRunMapper runMapper;
    private BusinessNumberGenerator numberGenerator;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportSubscriptionDeliveryServiceImpl service;

    @BeforeEach
    void setUp() {
        deliveryMapper = mock(ReportSubscriptionDeliveryMapper.class);
        subscriptionMapper = mock(ReportSubscriptionMapper.class);
        runMapper = mock(ReportRunMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportSubscriptionDeliveryTxService tx = new ReportSubscriptionDeliveryTxService(
                deliveryMapper, subscriptionMapper, numberGenerator, auditTrail, idempotencyGuard);
        service = new ReportSubscriptionDeliveryServiceImpl(tx, deliveryMapper, subscriptionMapper,
                runMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(
                eq(ReportSubscribeConstants.NUMBER_SUBSCRIPTION_DELIVERY), isNull()))
                .thenReturn("GAD-RDLV000001");
        when(deliveryMapper.update(isNull(), any())).thenReturn(1);
        when(subscriptionMapper.update(isNull(), any())).thenReturn(1);
        when(subscriptionMapper.selectById(9601L)).thenReturn(subscription(9601L, 1L, 2L, "ACTIVE"));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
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
        subscription.setSubscriptionStatus(status);
        return subscription;
    }

    private static ReportSubscriptionDelivery delivery(long id, long companyId, long subscriptionId,
                                                       String channel, String status) {
        ReportSubscriptionDelivery delivery = new ReportSubscriptionDelivery();
        delivery.setId(id);
        delivery.setCompanyId(companyId);
        delivery.setSubscriptionId(subscriptionId);
        delivery.setDeliveryNo("GAD-RDLV000009");
        delivery.setDeliveryChannel(channel);
        delivery.setRecipientSnapshot("finance@bory.com");
        delivery.setDeliveryStatus(status);
        delivery.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return delivery;
    }

    private static ReportRun run(long id, long companyId, long reportId) {
        ReportRun run = new ReportRun();
        run.setId(id);
        run.setCompanyId(companyId);
        run.setReportId(reportId);
        return run;
    }

    private static ReportSubscriptionDeliveryCreateRequest createRequest() {
        ReportSubscriptionDeliveryCreateRequest request = new ReportSubscriptionDeliveryCreateRequest();
        request.setCompanyId(1L);
        request.setSubscriptionId(9601L);
        request.setDeliveryChannel("email");
        request.setRecipientSnapshot(" finance@bory.com ");
        request.setReason("手动触发发送");
        return request;
    }

    private static ReportSubscriptionDeliveryActionRequest actionRequest() {
        ReportSubscriptionDeliveryActionRequest request = new ReportSubscriptionDeliveryActionRequest();
        request.setCompanyId(1L);
        request.setReason("发送处理");
        return request;
    }

    private void stubOwnedDelivery(ReportSubscriptionDelivery current) {
        when(deliveryMapper.selectById(current.getId())).thenReturn(current);
    }

    // ------------------------------------------------------------ 创建

    @Test
    void create_defaultsPendingWithNumberAuditAndRecord() {
        when(deliveryMapper.insert(any(ReportSubscriptionDelivery.class))).thenAnswer(inv -> {
            ReportSubscriptionDelivery entity = inv.getArgument(0);
            entity.setId(9701L);
            return 1;
        });
        String id = service.create(createRequest(), "k");
        assertEquals("9701", id);
        ArgumentCaptor<ReportSubscriptionDelivery> captor =
                ArgumentCaptor.forClass(ReportSubscriptionDelivery.class);
        verify(deliveryMapper).insert(captor.capture());
        ReportSubscriptionDelivery saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(9601L, saved.getSubscriptionId());
        assertNull(saved.getReportRunId());
        assertEquals("GAD-RDLV000001", saved.getDeliveryNo());
        assertEquals("EMAIL", saved.getDeliveryChannel());
        assertEquals("finance@bory.com", saved.getRecipientSnapshot());
        assertEquals("PENDING", saved.getDeliveryStatus());
        assertNotNull(saved.getCreatedAt());
        verify(numberGenerator).next(ReportSubscribeConstants.NUMBER_SUBSCRIPTION_DELIVERY, null);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9701L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("PENDING"), eq(ReportSubscribeConstants.ACTION_CREATE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9701L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsManualDeliveryNo() {
        ReportSubscriptionDeliveryCreateRequest request = createRequest();
        request.setDeliveryNo("GAD-RDLV999999");
        assertMessage("发送编号由系统生成，不允许手工填写", () -> service.create(request, "k"));
        verify(deliveryMapper, never()).insert(any(ReportSubscriptionDelivery.class));
    }

    @Test
    void create_rejectsMissingForeignOrUnauthorizedSubscription() {
        when(subscriptionMapper.selectById(9601L)).thenReturn(null);
        assertMessage("报表订阅不存在或无权访问", () -> service.create(createRequest(), "k"));

        when(subscriptionMapper.selectById(9601L))
                .thenReturn(subscription(9601L, 2L, 2L, "ACTIVE"));
        assertMessage("报表订阅不存在或无权访问", () -> service.create(createRequest(), "k"));

        when(subscriptionMapper.selectById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "PAUSED"));
        assertMessage("订阅未生效(ACTIVE)，不允许发送，当前状态：PAUSED",
                () -> service.create(createRequest(), "k"));

        when(subscriptionMapper.selectById(9601L))
                .thenReturn(subscription(9601L, 1L, 9L, "ACTIVE"));
        assertMessage("订阅接收对象授权已失效，不允许发送",
                () -> service.create(createRequest(), "k"));
        verify(deliveryMapper, never()).insert(any(ReportSubscriptionDelivery.class));
    }

    @Test
    void create_validatesChannelRunSnapshotAndLength() {
        ReportSubscriptionDeliveryCreateRequest badChannel =
                createRequest();
        badChannel.setDeliveryChannel("SMS");
        assertMessage("发送渠道不正确：SMS", () -> service.create(badChannel, "k"));

        ReportSubscriptionDeliveryCreateRequest mismatch = createRequest();
        mismatch.setDeliveryChannel("in_app");
        assertMessage("发送渠道与订阅配置不一致", () -> service.create(mismatch, "k"));

        ReportSubscriptionDeliveryCreateRequest missingRun = createRequest();
        missingRun.setReportRunId(9801L);
        when(runMapper.selectById(9801L)).thenReturn(null);
        assertMessage("报表运行记录不存在或无权访问",
                () -> service.create(missingRun, "k"));

        when(runMapper.selectById(9801L)).thenReturn(run(9801L, 2L, 3001L));
        assertMessage("报表运行记录不存在或无权访问",
                () -> service.create(missingRun, "k"));

        when(runMapper.selectById(9801L)).thenReturn(run(9801L, 1L, 3999L));
        assertMessage("报表运行记录与订阅报表不匹配",
                () -> service.create(missingRun, "k"));

        ReportSubscriptionDeliveryCreateRequest noRecipient = createRequest();
        noRecipient.setRecipientSnapshot("  ");
        assertMessage("接收对象快照不能为空", () -> service.create(noRecipient, "k"));

        ReportSubscriptionDeliveryCreateRequest longRecipient = createRequest();
        longRecipient.setRecipientSnapshot(
                "r".repeat(ReportSubscribeConstants.RECIPIENT_MAX_LEN + 1));
        assertMessage("接收对象快照超长，最多 " + ReportSubscribeConstants.RECIPIENT_MAX_LEN
                + " 字符", () -> service.create(longRecipient, "k"));
        verify(deliveryMapper, never()).insert(any(ReportSubscriptionDelivery.class));
    }

    @Test
    void create_acceptsMatchingReportRunAndReplaysOrTranslatesDuplicate() {
        ReportSubscriptionDeliveryCreateRequest withRun = createRequest();
        withRun.setReportRunId(9801L);
        when(runMapper.selectById(9801L)).thenReturn(run(9801L, 1L, 3001L));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(777L);
        assertEquals("777", service.create(withRun, "k"));
        verify(deliveryMapper, never()).insert(any(ReportSubscriptionDelivery.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(deliveryMapper.insert(any(ReportSubscriptionDelivery.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertMessage("发送编号已存在", () -> service.create(createRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 发送

    @Test
    void send_revalidatesAuthorizationAtSendInService() {
        ReportSubscription activeOwned = subscription(9601L, 1L, 2L, "ACTIVE");
        ReportSubscriptionDelivery pending = delivery(9701L, 1L, 9601L, "EMAIL", "PENDING");
        stubOwnedDelivery(pending);
        when(subscriptionMapper.selectById(9601L))
                .thenReturn(activeOwned, subscription(9601L, 1L, 2L, "PAUSED"));
        assertMessage("订阅未生效(ACTIVE)，不允许发送，当前状态：PAUSED",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        when(subscriptionMapper.selectById(9601L))
                .thenReturn(subscription(9601L, 1L, 9L, "ACTIVE"));
        assertMessage("报表订阅发送记录不存在或无权访问",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        when(subscriptionMapper.selectById(9601L))
                .thenReturn(activeOwned, subscription(9601L, 2L, 2L, "ACTIVE"));
        assertMessage("报表订阅不存在或无权访问",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        when(subscriptionMapper.selectById(9601L)).thenReturn(activeOwned);
        ReportSubscriptionDelivery wrongChannel = delivery(9702L, 1L, 9601L, "IN_APP", "PENDING");
        stubOwnedDelivery(wrongChannel);
        assertMessage("发送渠道与订阅配置不一致",
                () -> service.send(1L, 9702L, actionRequest(), "k"));
        verify(deliveryMapper, never()).update(isNull(), any());
    }

    @Test
    void send_rejectsNonSendableStatuses() {
        ReportSubscriptionDelivery success = delivery(9701L, 1L, 9601L, "EMAIL", "SUCCESS");
        stubOwnedDelivery(success);
        assertMessage("当前状态 SUCCESS 不允许发送订阅",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        ReportSubscriptionDelivery sending = delivery(9702L, 1L, 9601L, "EMAIL", "SENDING");
        stubOwnedDelivery(sending);
        assertMessage("当前状态 SENDING 不允许发送订阅",
                () -> service.send(1L, 9702L, actionRequest(), "k"));
        verify(deliveryMapper, never()).update(isNull(), any());
    }

    @Test
    void send_transitionsPendingToSendingWithAuditAndRecord() {
        ReportSubscriptionDelivery pending = delivery(9701L, 1L, 9601L, "EMAIL", "PENDING");
        stubOwnedDelivery(pending);
        when(deliveryMapper.lockById(9701L)).thenReturn(pending);
        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "ACTIVE"));
        service.send(1L, 9701L, actionRequest(), "k");
        verify(deliveryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9701L), eq(StatusLog.DIM_BUSINESS),
                eq("PENDING"), eq("SENDING"), eq(ReportSubscribeConstants.ACTION_SEND),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9701L), eq(1L), eq(2L));
    }

    @Test
    void send_retriesFailedAndTranslatesCasConflict() {
        ReportSubscriptionDelivery failed = delivery(9701L, 1L, 9601L, "EMAIL", "FAILED");
        stubOwnedDelivery(failed);
        when(deliveryMapper.lockById(9701L)).thenReturn(failed);
        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "ACTIVE"));
        service.send(1L, 9701L, actionRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9701L), eq(StatusLog.DIM_BUSINESS),
                eq("FAILED"), eq("SENDING"), eq(ReportSubscribeConstants.ACTION_SEND),
                eq(operator), anyString());

        when(deliveryMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表订阅发送记录已被他人修改或删除，请刷新后重试",
                () -> service.send(1L, 9701L, actionRequest(), "k"));
    }

    @Test
    void send_revalidatesInsideTxWithLock() {
        ReportSubscriptionDelivery pending = delivery(9701L, 1L, 9601L, "EMAIL", "PENDING");
        stubOwnedDelivery(pending);
        when(deliveryMapper.lockById(9701L)).thenReturn(pending);

        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "PAUSED"));
        assertMessage("订阅未生效(ACTIVE)，不允许发送，当前状态：PAUSED",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 9L, "ACTIVE"));
        assertMessage("订阅接收对象授权已失效，不允许发送",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        ReportSubscription lockedOtherChannel = subscription(9601L, 1L, 2L, "ACTIVE");
        lockedOtherChannel.setDeliveryChannel("IN_APP");
        when(subscriptionMapper.lockById(9601L)).thenReturn(lockedOtherChannel);
        assertMessage("发送渠道与订阅配置不一致",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9602L, 2L, 2L, "ACTIVE"));
        assertMessage("报表订阅不存在或无权访问",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        when(deliveryMapper.lockById(9701L))
                .thenReturn(delivery(9701L, 1L, 9601L, "EMAIL", "SUCCESS"));
        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "ACTIVE"));
        assertMessage("当前状态 SUCCESS 不允许发送订阅",
                () -> service.send(1L, 9701L, actionRequest(), "k"));

        when(deliveryMapper.lockById(9701L))
                .thenReturn(delivery(9701L, 2L, 9601L, "EMAIL", "PENDING"));
        assertMessage("报表订阅发送记录不存在或无权访问",
                () -> service.send(1L, 9701L, actionRequest(), "k"));
        verify(deliveryMapper, never()).update(isNull(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 完成 / 失败

    @Test
    void complete_requiresSendingAndWritesBackSubscriptionLastDeliveryAt() {
        ReportSubscriptionDelivery pending = delivery(9701L, 1L, 9601L, "EMAIL", "PENDING");
        stubOwnedDelivery(pending);
        assertMessage("仅发送中(SENDING)的发送记录可完成，当前状态：PENDING",
                () -> service.complete(1L, 9701L, actionRequest(), "k"));

        ReportSubscriptionDelivery sending = delivery(9702L, 1L, 9601L, "EMAIL", "SENDING");
        stubOwnedDelivery(sending);
        when(deliveryMapper.lockById(9702L)).thenReturn(sending);
        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "ACTIVE"));
        service.complete(1L, 9702L, actionRequest(), "k");
        verify(deliveryMapper).update(isNull(), any());
        verify(subscriptionMapper).lockById(9601L);
        verify(subscriptionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9702L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("SUCCESS"), eq(ReportSubscribeConstants.ACTION_COMPLETE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9702L), eq(1L), eq(2L));
    }

    @Test
    void complete_handlesMissingSubscriptionAndCasConflicts() {
        ReportSubscriptionDelivery sending = delivery(9702L, 1L, 9601L, "EMAIL", "SENDING");
        stubOwnedDelivery(sending);
        when(deliveryMapper.lockById(9702L)).thenReturn(sending);

        when(subscriptionMapper.lockById(9601L)).thenReturn(null);
        assertMessage("报表订阅不存在或无权访问",
                () -> service.complete(1L, 9702L, actionRequest(), "k"));

        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 2L, 2L, "ACTIVE"));
        assertMessage("报表订阅不存在或无权访问",
                () -> service.complete(1L, 9702L, actionRequest(), "k"));

        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "ACTIVE"));
        when(subscriptionMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表订阅已被他人修改或删除，请刷新后重试",
                () -> service.complete(1L, 9702L, actionRequest(), "k"));

        when(subscriptionMapper.update(isNull(), any())).thenReturn(1);
        when(deliveryMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表订阅发送记录已被他人修改或删除，请刷新后重试",
                () -> service.complete(1L, 9702L, actionRequest(), "k"));
    }

    @Test
    void fail_validatesErrorMessageAndRequiresSending() {
        ReportSubscriptionDeliveryActionRequest nullError = actionRequest();
        assertMessage("失败原因不能为空", () -> service.fail(1L, 9701L, nullError, "k"));

        ReportSubscriptionDeliveryActionRequest blankError = actionRequest();
        blankError.setErrorMessage("   ");
        assertMessage("失败原因不能为空", () -> service.fail(1L, 9701L, blankError, "k"));

        ReportSubscriptionDeliveryActionRequest longError = actionRequest();
        longError.setErrorMessage("e".repeat(ReportSubscribeConstants.ERROR_MESSAGE_MAX_LEN + 1));
        assertMessage("失败原因超长，最多 " + ReportSubscribeConstants.ERROR_MESSAGE_MAX_LEN
                + " 字符", () -> service.fail(1L, 9701L, longError, "k"));

        ReportSubscriptionDelivery pending = delivery(9701L, 1L, 9601L, "EMAIL", "PENDING");
        stubOwnedDelivery(pending);
        ReportSubscriptionDeliveryActionRequest withError = actionRequest();
        withError.setErrorMessage("SMTP 超时");
        assertMessage("仅发送中(SENDING)的发送记录可标记失败，当前状态：PENDING",
                () -> service.fail(1L, 9701L, withError, "k"));
        verify(deliveryMapper, never()).update(isNull(), any());
    }

    @Test
    void fail_transitionsSendingToFailedWithAuditAndCas() {
        ReportSubscriptionDelivery sending = delivery(9702L, 1L, 9601L, "EMAIL", "SENDING");
        stubOwnedDelivery(sending);
        when(deliveryMapper.lockById(9702L)).thenReturn(sending);
        ReportSubscriptionDeliveryActionRequest request = actionRequest();
        request.setErrorMessage("SMTP 超时");
        service.fail(1L, 9702L, request, "k");
        verify(deliveryMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9702L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("FAILED"), eq(ReportSubscribeConstants.ACTION_FAIL),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9702L), eq(1L), eq(2L));

        when(deliveryMapper.lockById(9702L))
                .thenReturn(delivery(9702L, 1L, 9601L, "EMAIL", "SUCCESS"));
        assertMessage("仅发送中(SENDING)的发送记录可标记失败，当前状态：SUCCESS",
                () -> service.fail(1L, 9702L, request, "k"));

        when(deliveryMapper.lockById(9702L)).thenReturn(sending);
        when(deliveryMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表订阅发送记录已被他人修改或删除，请刷新后重试",
                () -> service.fail(1L, 9702L, request, "k"));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_isOwnerScopedAndCompanyIsolated() {
        ReportSubscriptionDelivery sending = delivery(9702L, 1L, 9601L, "EMAIL", "SENDING");
        sending.setErrorMessage("超时");
        when(deliveryMapper.selectById(9702L)).thenReturn(sending);
        ReportSubscriptionDeliveryVO vo = service.detail(1L, 9702L);
        assertEquals("9702", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("9601", vo.getSubscriptionId());
        assertEquals("GAD-RDLV000009", vo.getDeliveryNo());
        assertEquals("EMAIL", vo.getDeliveryChannel());
        assertEquals("finance@bory.com", vo.getRecipientSnapshot());
        assertEquals("SENDING", vo.getDeliveryStatus());
        assertEquals("超时", vo.getErrorMessage());

        ReportSubscriptionDelivery foreign = delivery(9703L, 2L, 9601L, "EMAIL", "PENDING");
        when(deliveryMapper.selectById(9703L)).thenReturn(foreign);
        assertMessage("报表订阅发送记录不存在或无权访问", () -> service.detail(1L, 9703L));

        when(deliveryMapper.selectById(9704L)).thenReturn(null);
        assertMessage("报表订阅发送记录不存在或无权访问", () -> service.detail(1L, 9704L));

        ReportSubscriptionDelivery notOwned = delivery(9705L, 1L, 9601L, "EMAIL", "PENDING");
        when(deliveryMapper.selectById(9705L)).thenReturn(notOwned);
        when(subscriptionMapper.selectById(9601L))
                .thenReturn(subscription(9601L, 1L, 9L, "ACTIVE"));
        assertMessage("报表订阅发送记录不存在或无权访问", () -> service.detail(1L, 9705L));

        when(subscriptionMapper.selectById(9601L)).thenReturn(null);
        assertMessage("报表订阅发送记录不存在或无权访问", () -> service.detail(1L, 9705L));
    }

    @Test
    void page_restrictsToOwnSubscriptionsAndValidatesFilters() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        ReportSubscriptionDeliveryQuery badChannel = new ReportSubscriptionDeliveryQuery();
        badChannel.setCompanyId(1L);
        badChannel.setDeliveryChannel("SMS");
        assertMessage("发送渠道不正确：SMS", () -> service.page(badChannel));
        ReportSubscriptionDeliveryQuery badStatus = new ReportSubscriptionDeliveryQuery();
        badStatus.setCompanyId(1L);
        badStatus.setDeliveryStatus("SENT");
        assertMessage("发送状态不正确：SENT", () -> service.page(badStatus));
        ReportSubscriptionDeliveryQuery badId = new ReportSubscriptionDeliveryQuery();
        badId.setCompanyId(1L);
        badId.setSubscriptionId(0L);
        assertMessage("订阅ID格式不正确", () -> service.page(badId));

        when(subscriptionMapper.selectList(any())).thenReturn(List.of());
        ReportSubscriptionDeliveryQuery emptyMine = new ReportSubscriptionDeliveryQuery();
        emptyMine.setCompanyId(1L);
        assertEquals(0L, service.page(emptyMine).getTotal());
        verify(deliveryMapper, never()).selectPage(any(), any());

        when(subscriptionMapper.selectList(any()))
                .thenReturn(List.of(subscription(9601L, 1L, 2L, "ACTIVE")));
        ReportSubscriptionDeliveryQuery foreignSubscription = new ReportSubscriptionDeliveryQuery();
        foreignSubscription.setCompanyId(1L);
        foreignSubscription.setSubscriptionId(9699L);
        assertEquals(0L, service.page(foreignSubscription).getTotal());
        verify(deliveryMapper, never()).selectPage(any(), any());

        when(deliveryMapper.selectPage(any(), any())).thenReturn(null);
        ReportSubscriptionDeliveryQuery nullSource = new ReportSubscriptionDeliveryQuery();
        nullSource.setCompanyId(1L);
        nullSource.setSubscriptionId(9601L);
        assertEquals(0L, service.page(nullSource).getTotal());

        Page<ReportSubscriptionDelivery> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(delivery(9702L, 1L, 9601L, "EMAIL", "SENDING")));
        when(deliveryMapper.selectPage(any(), any())).thenReturn(page);
        ReportSubscriptionDeliveryQuery query = new ReportSubscriptionDeliveryQuery();
        query.setCompanyId(1L);
        query.setDeliveryStatus("sending");
        query.setKeyword("finance");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9702", result.getRecords().get(0).getId());
        verify(deliveryMapper, times(2)).selectPage(any(), any());
    }

    // ------------------------------------------------------------ 公共守卫

    @Test
    void actions_resolveCompanyWritableAndReplay() {
        ReportSubscriptionDeliveryActionRequest mismatch = actionRequest();
        mismatch.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.send(1L, 9701L, mismatch, "k"));

        ReportSubscriptionDeliveryActionRequest noCompany = new ReportSubscriptionDeliveryActionRequest();
        assertMessage("缺少公司ID", () -> service.send(null, 9701L, noCompany, "k"));
        assertMessage("缺少公司ID", () -> service.complete(null, 9701L, noCompany, "k"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(1L);
        service.send(1L, 9701L, actionRequest(), "k");
        service.complete(1L, 9701L, actionRequest(), "k");
        ReportSubscriptionDeliveryActionRequest failRequest = actionRequest();
        failRequest.setErrorMessage("SMTP 超时");
        service.fail(1L, 9701L, failRequest, "k");
        verify(deliveryMapper, never()).selectById(anyLong());
        verify(deliveryMapper, never()).lockById(anyLong());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        ReportSubscriptionDelivery pending = delivery(9701L, 1L, 9601L, "EMAIL", "PENDING");
        stubOwnedDelivery(pending);
        when(deliveryMapper.lockById(9701L)).thenReturn(pending);
        when(subscriptionMapper.lockById(9601L))
                .thenReturn(subscription(9601L, 1L, 2L, "ACTIVE"));
        org.mockito.Mockito.clearInvocations(companyScopeResolver);
        service.send(1L, 9701L, actionRequest(), "k");
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void constants_deliveryStatusesTransitionsAndSendable() {
        assertEquals(4, ReportSubscribeConstants.DELIVERY_STATUSES.size());
        assertTrue(ReportSubscribeConstants.canDeliveryTransit("PENDING", "SENDING"));
        assertTrue(ReportSubscribeConstants.canDeliveryTransit("FAILED", "SENDING"));
        assertTrue(ReportSubscribeConstants.canDeliveryTransit("SENDING", "SUCCESS"));
        assertTrue(ReportSubscribeConstants.canDeliveryTransit("SENDING", "FAILED"));
        assertFalse(ReportSubscribeConstants.canDeliveryTransit("SUCCESS", "SENDING"));
        assertFalse(ReportSubscribeConstants.canDeliveryTransit("SENDING", "PENDING"));
        assertFalse(ReportSubscribeConstants.canDeliveryTransit("PENDING", "SUCCESS"));
        assertTrue(ReportSubscribeConstants.isDeliverySendable("PENDING"));
        assertTrue(ReportSubscribeConstants.isDeliverySendable("FAILED"));
        assertFalse(ReportSubscribeConstants.isDeliverySendable("SENDING"));
        assertFalse(ReportSubscribeConstants.isDeliverySendable("SUCCESS"));
        assertEquals(3, ReportSubscribeConstants.DELIVERY_CHANNELS.size());
        assertEquals(3, ReportSubscribeConstants.EXPORT_FORMATS.size());
    }

    private static void assertNull(Object value) {
        org.junit.jupiter.api.Assertions.assertNull(value);
    }
}
