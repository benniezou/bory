package com.bory.gad.affair.mail;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.mail.constants.MailConstants;
import com.bory.gad.affair.mail.domain.MailHandover;
import com.bory.gad.affair.mail.domain.MailRegister;
import com.bory.gad.affair.mail.dto.MailActionRequest;
import com.bory.gad.affair.mail.dto.MailHandoverRequest;
import com.bory.gad.affair.mail.dto.MailUpsertRequest;
import com.bory.gad.affair.mail.mapper.MailRegisterMapper;
import com.bory.gad.affair.mail.service.impl.MailServiceImpl;
import com.bory.gad.affair.mail.service.impl.MailTxService;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.Mockito.when;

/**
 * 邮件快递：登记编号/默认值校验、仅 REGISTERED 可改、接收/通知/领取/交付/退回/取消状态守卫、
 * 交接登记按类型联动主档状态及公司隔离。
 */
class MailGuardTest extends Affair2BGuardTestBase {

    private MailTxService txService;

    private MailRegisterMapper mailMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private MailServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(MailTxService.class);
        mailMapper = mock(MailRegisterMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        service = new MailServiceImpl(txService, mailMapper, idempotencyGuard, companyScopeResolver,
                numberGenerator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(MailConstants.NUMBER_MAIL, 1L)).thenReturn("GAD-ML-000001");
    }

    private MailUpsertRequest createRequest() {
        MailUpsertRequest request = new MailUpsertRequest();
        request.setCompanyId(1L);
        request.setMailType("incoming");
        request.setRecipientName("张三");
        return request;
    }

    private MailRegister mail(long id, String status) {
        MailRegister mail = new MailRegister();
        mail.setId(id);
        mail.setCompanyId(1L);
        mail.setMailNo("GAD-ML-000001");
        mail.setMailType("INCOMING");
        mail.setMailCategory("PARCEL");
        mail.setRecipientName("张三");
        mail.setMailStatus(status);
        return mail;
    }

    private MailHandoverRequest handoverRequest(String type) {
        MailHandoverRequest request = new MailHandoverRequest();
        request.setHandoverType(type);
        request.setToPersonName("李四");
        return request;
    }

    private MailActionRequest action(String reason) {
        MailActionRequest request = new MailActionRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void create_generatesMailNoAndDefaultsRegistered() {
        when(txService.create(any(MailRegister.class), eq(operator), eq("k"), anyString())).thenReturn(10L);

        String result = service.create(createRequest(), "k");

        assertEquals("10", result);
        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        MailRegister saved = captor.getValue();
        assertEquals(MailConstants.STATUS_REGISTERED, saved.getMailStatus());
        assertEquals("GAD-ML-000001", saved.getMailNo());
        assertEquals("INCOMING", saved.getMailType());
        assertEquals("PARCEL", saved.getMailCategory());
        assertEquals(1, saved.getMailQuantity());
        assertEquals(2L, saved.getRegisteredBy());
        assertEquals(1L, saved.getCompanyId());
    }

    @Test
    void create_validatesRequiredFieldsAndQuantity() {
        ServiceException exNull = assertThrows(ServiceException.class,
                () -> service.create(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        MailUpsertRequest badType = createRequest();
        badType.setMailType("UNKNOWN");
        ServiceException exType = assertThrows(ServiceException.class, () -> service.create(badType, "k"));
        assertTrue(exType.getMessage().contains("邮件类型不正确"));

        MailUpsertRequest noRecipient = createRequest();
        noRecipient.setRecipientName(" ");
        ServiceException exRecipient = assertThrows(ServiceException.class,
                () -> service.create(noRecipient, "k"));
        assertTrue(exRecipient.getMessage().contains("收件人姓名不能为空"));

        MailUpsertRequest zeroQuantity = createRequest();
        zeroQuantity.setMailQuantity(0);
        ServiceException exQuantity = assertThrows(ServiceException.class,
                () -> service.create(zeroQuantity, "k"));
        assertTrue(exQuantity.getMessage().contains("邮件件数必须大于等于 1"));
    }

    @Test
    void update_onlyRegisteredAllowed() {
        MailUpsertRequest request = createRequest();
        request.setId(10L);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_RECEIVED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));
        assertTrue(ex.getMessage().contains("仅已登记的邮件快递可修改，当前状态：RECEIVED"));
        verify(txService, never()).updateRegistered(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_registeredSucceeds() {
        MailUpsertRequest request = createRequest();
        request.setId(10L);
        request.setMailCategory("document");
        MailRegister current = mail(10L, MailConstants.STATUS_REGISTERED);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);

        service.update(request, "k");

        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).updateRegistered(eq(1L), eq(current), captor.capture(), eq(operator), eq("k"),
                anyString());
        assertEquals("DOCUMENT", captor.getValue().getMailCategory());
        assertEquals(10L, captor.getValue().getId());
    }

    @Test
    void receive_requiresRegisteredAndTransitions() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_NOTIFIED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.receive(1L, 10L, "k"));
        assertTrue(ex.getMessage().contains("仅已登记的邮件快递可登记接收，当前状态：NOTIFIED"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_REGISTERED));
        service.receive(1L, 11L, "k");
        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).transition(eq(1L), eq(11L), eq(MailConstants.STATUS_REGISTERED), captor.capture(),
                eq(MailConstants.ACTION_RECEIVE), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_RECEIVED, captor.getValue().getMailStatus());
        assertNotNull(captor.getValue().getReceivedAt());
    }

    @Test
    void notify_requiresReceived() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_REGISTERED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.markNotified(1L, 10L, "k"));
        assertTrue(ex.getMessage().contains("仅已接收的邮件快递可登记通知取件，当前状态：REGISTERED"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_RECEIVED));
        service.markNotified(1L, 11L, "k");
        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).transition(eq(1L), eq(11L), eq(MailConstants.STATUS_RECEIVED), captor.capture(),
                eq(MailConstants.ACTION_NOTIFY), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_NOTIFIED, captor.getValue().getMailStatus());
        assertNotNull(captor.getValue().getNotifiedAt());
    }

    @Test
    void pickup_requiresNotified() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_RECEIVED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.pickup(1L, 10L, "k"));
        assertTrue(ex.getMessage().contains("仅已通知取件的邮件快递可登记领取，当前状态：RECEIVED"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_NOTIFIED));
        service.pickup(1L, 11L, "k");
        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).transition(eq(1L), eq(11L), eq(MailConstants.STATUS_NOTIFIED), captor.capture(),
                eq(MailConstants.ACTION_PICKUP), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_PICKED_UP, captor.getValue().getMailStatus());
        assertNotNull(captor.getValue().getPickedUpAt());
    }

    @Test
    void deliver_requiresNotifiedOrPickedUp() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_REGISTERED));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.deliver(1L, 10L, "k"));
        assertTrue(ex.getMessage().contains("仅已通知或已领取的邮件快递可登记交付，当前状态：REGISTERED"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_PICKED_UP));
        service.deliver(1L, 11L, "k");
        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).transition(eq(1L), eq(11L), eq(MailConstants.STATUS_PICKED_UP), captor.capture(),
                eq(MailConstants.ACTION_DELIVER), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_DELIVERED, captor.getValue().getMailStatus());
        assertNotNull(captor.getValue().getPickedUpAt());
    }

    @Test
    void returnMail_rejectsDeliveredAndCancelled() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_DELIVERED));
        ServiceException exDelivered = assertThrows(ServiceException.class,
                () -> service.returnMail(1L, 10L, action("退回"), "k"));
        assertTrue(exDelivered.getMessage().contains("当前状态不可退回，当前状态：DELIVERED"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_CANCELLED));
        ServiceException exCancelled = assertThrows(ServiceException.class,
                () -> service.returnMail(1L, 11L, null, "k"));
        assertTrue(exCancelled.getMessage().contains("当前状态不可退回，当前状态：CANCELLED"));
    }

    @Test
    void returnMail_allowedFromReceivedWithReason() {
        when(txService.selectInCompany(1L, 12L)).thenReturn(mail(12L, MailConstants.STATUS_RECEIVED));

        service.returnMail(1L, 12L, action("收件人拒收"), "k");

        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).transition(eq(1L), eq(12L), eq(MailConstants.STATUS_RECEIVED), captor.capture(),
                eq(MailConstants.ACTION_RETURN), eq("收件人拒收"), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_RETURNED, captor.getValue().getMailStatus());
    }

    @Test
    void cancel_rejectsPickedUpAndDelivered() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_PICKED_UP));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 10L, action("取消"), "k"));
        assertTrue(ex.getMessage().contains("当前状态不可取消，当前状态：PICKED_UP"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_DELIVERED));
        ServiceException exDelivered = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 11L, null, "k"));
        assertTrue(exDelivered.getMessage().contains("当前状态不可取消，当前状态：DELIVERED"));
    }

    @Test
    void cancel_registeredSucceeds() {
        when(txService.selectInCompany(1L, 12L)).thenReturn(mail(12L, MailConstants.STATUS_REGISTERED));

        service.cancel(1L, 12L, action("重复登记"), "k");

        ArgumentCaptor<MailRegister> captor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).transition(eq(1L), eq(12L), eq(MailConstants.STATUS_REGISTERED), captor.capture(),
                eq(MailConstants.ACTION_CANCEL), eq("重复登记"), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_CANCELLED, captor.getValue().getMailStatus());
    }

    @Test
    void addHandover_receiveTransitionsMailAndRecordsHandover() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_REGISTERED));
        when(txService.addHandover(eq(1L), any(MailRegister.class), any(MailRegister.class),
                any(MailHandover.class), eq(operator), eq("k"), anyString())).thenReturn(55L);

        String result = service.addHandover(1L, 10L, handoverRequest("receive"), "k");

        assertEquals("55", result);
        ArgumentCaptor<MailRegister> mailCaptor = ArgumentCaptor.forClass(MailRegister.class);
        ArgumentCaptor<MailHandover> handoverCaptor = ArgumentCaptor.forClass(MailHandover.class);
        verify(txService).addHandover(eq(1L), any(MailRegister.class), mailCaptor.capture(),
                handoverCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_RECEIVED, mailCaptor.getValue().getMailStatus());
        assertNotNull(mailCaptor.getValue().getReceivedAt());
        MailHandover saved = handoverCaptor.getValue();
        assertEquals("RECEIVE", saved.getHandoverType());
        assertEquals("李四", saved.getToPersonName());
        assertEquals("user-2", saved.getFromPersonName());
        assertEquals(2L, saved.getRecordedBy());
        assertNotNull(saved.getHandoverAt());
    }

    @Test
    void addHandover_deliverRequiresNotifiedOrPickedUp() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_REGISTERED));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.addHandover(1L, 10L, handoverRequest("DELIVER"), "k"));
        assertTrue(ex.getMessage().contains("当前状态不能登记交付交接，当前状态：REGISTERED"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_PICKED_UP));
        when(txService.addHandover(eq(1L), any(MailRegister.class), any(MailRegister.class),
                any(MailHandover.class), eq(operator), eq("k"), anyString())).thenReturn(56L);
        service.addHandover(1L, 11L, handoverRequest("DELIVER"), "k");
        ArgumentCaptor<MailRegister> mailCaptor = ArgumentCaptor.forClass(MailRegister.class);
        verify(txService).addHandover(eq(1L), any(MailRegister.class), mailCaptor.capture(),
                any(MailHandover.class), eq(operator), eq("k"), anyString());
        assertEquals(MailConstants.STATUS_DELIVERED, mailCaptor.getValue().getMailStatus());
    }

    @Test
    void addHandover_cancelledMailRejectedAndTransferKeepsStatus() {
        when(txService.selectInCompany(1L, 10L)).thenReturn(mail(10L, MailConstants.STATUS_CANCELLED));
        ServiceException exCancelled = assertThrows(ServiceException.class,
                () -> service.addHandover(1L, 10L, handoverRequest("TRANSFER"), "k"));
        assertTrue(exCancelled.getMessage().contains("邮件已取消，不能登记交接"));

        when(txService.selectInCompany(1L, 11L)).thenReturn(mail(11L, MailConstants.STATUS_RECEIVED));
        when(txService.addHandover(eq(1L), any(MailRegister.class), isNull(), any(MailHandover.class),
                eq(operator), eq("k"), anyString())).thenReturn(57L);
        assertEquals("57", service.addHandover(1L, 11L, handoverRequest("TRANSFER"), "k"));
    }

    @Test
    void addHandover_validatesTypeAndReceiver() {
        ServiceException exNull = assertThrows(ServiceException.class,
                () -> service.addHandover(1L, 10L, null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        MailHandoverRequest badType = handoverRequest("MOVE");
        ServiceException exType = assertThrows(ServiceException.class,
                () -> service.addHandover(1L, 10L, badType, "k"));
        assertTrue(exType.getMessage().contains("交接类型不正确"));

        MailHandoverRequest noReceiver = handoverRequest("RECEIVE");
        noReceiver.setToPersonName(" ");
        ServiceException exReceiver = assertThrows(ServiceException.class,
                () -> service.addHandover(1L, 10L, noReceiver, "k"));
        assertTrue(exReceiver.getMessage().contains("接收人姓名不能为空"));
    }

    @Test
    void idempotentReplaySkipsDuplicateTransition() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.receive(1L, 10L, "k");

        verify(txService, never()).selectInCompany(any(), any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void companyIsolation_missingMailRejected() {
        when(txService.selectInCompany(2L, 10L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.receive(2L, 10L, "k"));
        assertTrue(ex.getMessage().contains("邮件快递登记不存在或无权访问"));
    }

    @Test
    void missingCompanyRejected() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.receive(null, 10L, "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        ServiceException exDetail = assertThrows(ServiceException.class, () -> service.detail(0L, 10L));
        assertTrue(exDetail.getMessage().contains("缺少公司ID"));
        ServiceException exHandovers = assertThrows(ServiceException.class,
                () -> service.handovers(1L, 999L));
        assertTrue(exHandovers.getMessage().contains("邮件快递登记不存在或无权访问"));
        ServiceException exNullQuery = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNullQuery.getMessage().contains("查询条件不能为空"));
    }
}
