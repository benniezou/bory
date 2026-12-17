package com.bory.gad.dorm.residence;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormCheckinHandover;
import com.bory.gad.dorm.residence.dto.DormHandoverConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormHandoverCreateRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormCheckinHandoverMapper;
import com.bory.gad.dorm.residence.service.impl.DormHandoverServiceImpl;
import com.bory.gad.dorm.residence.service.impl.DormHandoverTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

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

/** 入住交接守卫：仅 CHECKED_IN 分配可创建交接、单号事务内生成、员工确认仅一次（校验 + CAS）。 */
class DormHandoverGuardTest extends DormResidenceGuardTestBase {

    private DormHandoverTxService txMock;

    private DormHandoverTxService realTx;

    private DormCheckinHandoverMapper handoverMapper;

    private DormAllocationMapper allocationMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormHandoverServiceImpl service;

    @BeforeEach
    void setUp() {
        txMock = mock(DormHandoverTxService.class);
        handoverMapper = mock(DormCheckinHandoverMapper.class);
        allocationMapper = mock(DormAllocationMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        realTx = new DormHandoverTxService(handoverMapper, businessHistoryService, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new DormHandoverServiceImpl(txMock, handoverMapper, allocationMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormResidenceConstants.NUMBER_HANDOVER), isNull()))
                .thenReturn("GAD-DH000001");
    }

    private static DormAllocation allocation(long id, long companyId, String status) {
        DormAllocation allocation = new DormAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setEmployeeId(9L);
        allocation.setStatus(status);
        return allocation;
    }

    private static DormCheckinHandover handover(long id, long companyId, long allocationId,
                                                Integer confirmed) {
        DormCheckinHandover handover = new DormCheckinHandover();
        handover.setId(id);
        handover.setCompanyId(companyId);
        handover.setHandoverNo("GAD-DH000009");
        handover.setAllocationId(allocationId);
        handover.setEmployeeId(9L);
        handover.setHandoverAt(LocalDateTime.of(2026, 5, 1, 9, 0));
        handover.setKeyCount(2);
        handover.setCardCount(1);
        handover.setEmployeeConfirmed(confirmed);
        handover.setHandedOverBy(1L);
        handover.setCreatedAt(LocalDateTime.of(2026, 5, 1, 9, 0));
        return handover;
    }

    private DormHandoverCreateRequest createRequest() {
        DormHandoverCreateRequest request = new DormHandoverCreateRequest();
        request.setCompanyId(1L);
        request.setAllocationId(100L);
        request.setKeyCount(2);
        request.setCardCount(1);
        request.setFacilitySnapshot("{\"items\":[\"钥匙\",\"门禁卡\"]}");
        request.setRoomCondition(" 良好 ");
        request.setRemark(" 备注 ");
        return request;
    }

    @Test
    void create_rejectsManualNoAndNonCheckedInAllocation() {
        DormHandoverCreateRequest manual = createRequest();
        manual.setHandoverNo("GAD-DH999999");
        ServiceException manualEx = assertThrows(ServiceException.class,
                () -> service.create(manual, "k"));
        assertEquals("入住交接编号由系统生成，不允许手工指定", manualEx.getMessage());

        when(allocationMapper.selectById(100L)).thenReturn(allocation(100L, 1L, "RESERVED"));
        ServiceException stateEx = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("入住分配不是已入住(CHECKED_IN)状态，不能创建入住交接", stateEx.getMessage());

        when(allocationMapper.selectById(100L)).thenReturn(allocation(100L, 2L, "CHECKED_IN"));
        ServiceException crossEx = assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k"));
        assertEquals("入住分配不存在或无权访问", crossEx.getMessage());
    }

    @Test
    void create_validatesEmployeeFacilityJsonAndCounts() {
        when(allocationMapper.selectById(100L)).thenReturn(
                allocation(100L, 1L, "CHECKED_IN"));

        DormHandoverCreateRequest employeeMismatch = createRequest();
        employeeMismatch.setEmployeeId(10L);
        ServiceException employeeEx = assertThrows(ServiceException.class,
                () -> service.create(employeeMismatch, "k"));
        assertEquals("交接员工与入住分配不一致", employeeEx.getMessage());

        DormHandoverCreateRequest badJson = createRequest();
        badJson.setFacilitySnapshot("{not-json");
        ServiceException jsonEx = assertThrows(ServiceException.class,
                () -> service.create(badJson, "k"));
        assertEquals("设施设备快照必须是合法的 JSON", jsonEx.getMessage());

        DormHandoverCreateRequest negative = createRequest();
        negative.setKeyCount(-1);
        ServiceException countEx = assertThrows(ServiceException.class,
                () -> service.create(negative, "k"));
        assertTrue(countEx.getMessage().contains("钥匙数量"));
    }

    @Test
    void create_buildsHandoverFromAllocationAndDelegatesToTx() {
        when(allocationMapper.selectById(100L)).thenReturn(allocation(100L, 1L, "CHECKED_IN"));
        when(txMock.create(any(DormCheckinHandover.class), anyString(), any(), eq("k"), anyString()))
                .thenReturn(700L);
        assertEquals("700", service.create(createRequest(), "k"));
        ArgumentCaptor<DormCheckinHandover> captor = ArgumentCaptor.forClass(DormCheckinHandover.class);
        verify(txMock).create(captor.capture(), anyString(), eq(operator), eq("k"), anyString());
        DormCheckinHandover saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(100L, saved.getAllocationId());
        assertEquals(9L, saved.getEmployeeId());
        assertEquals(2, saved.getKeyCount());
        assertEquals(1, saved.getCardCount());
        assertEquals("{\"items\":[\"钥匙\",\"门禁卡\"]}", saved.getFacilitySnapshot());
        assertEquals("良好", saved.getRoomCondition());
        assertEquals("备注", saved.getRemark());
        assertNotNull(saved.getHandoverAt());
        assertNull(saved.getHandoverNo());
        assertNull(saved.getEmployeeConfirmed());
    }

    @Test
    void confirm_serviceRejectsRepeatAndCrossCompany() {
        when(handoverMapper.selectById(700L)).thenReturn(handover(700L, 1L, 100L, 1));
        DormHandoverConfirmRequest request = new DormHandoverConfirmRequest();
        ServiceException repeated = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 700L, request, "k"));
        assertEquals("入住交接已确认，不允许重复确认", repeated.getMessage());
        verify(txMock, never()).confirm(any(), any(), anyString(), any(), anyString(), anyString());

        when(handoverMapper.selectById(701L)).thenReturn(handover(701L, 2L, 100L, 0));
        ServiceException cross = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 701L, request, "k"));
        assertEquals("入住交接不存在或无权访问", cross.getMessage());

        when(handoverMapper.selectById(702L)).thenReturn(handover(702L, 1L, 100L, 0));
        request.setReceivedBy(11L);
        service.confirm(1L, 702L, request, "k");
        verify(txMock).confirm(any(DormCheckinHandover.class), eq(11L), eq("员工确认入住交接"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void txCreate_generatesNumberAndCreatesPendingHandoverWithAllocationHistory() {
        when(handoverMapper.insert(any(DormCheckinHandover.class))).thenAnswer(inv -> {
            DormCheckinHandover saved = inv.getArgument(0);
            saved.setId(700L);
            return 1;
        });
        DormCheckinHandover handover = new DormCheckinHandover();
        handover.setCompanyId(1L);
        handover.setAllocationId(100L);
        handover.setEmployeeId(9L);
        handover.setKeyCount(2);
        handover.setCardCount(1);
        String reason = DormResidenceConstants.DEFAULT_HANDOVER_CREATE_REASON;
        Long id = realTx.create(handover, reason, operator, "k", "fp-handover");
        assertEquals(700L, id);
        assertEquals("GAD-DH000001", handover.getHandoverNo());
        assertEquals(0, handover.getEmployeeConfirmed());
        assertEquals(2L, handover.getHandedOverBy());
        assertNull(handover.getEmployeeConfirmedAt());
        assertNull(handover.getReceivedBy());
        verify(numberGenerator).next(DormResidenceConstants.NUMBER_HANDOVER, null);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_ALLOCATION),
                eq(100L), eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), anyString(), eq(reason), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_HANDOVER), eq(700L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("PENDING"),
                eq(DormResidenceConstants.ACTION_CREATE), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_HANDOVER), eq("k"),
                eq("fp-handover"), eq(700L), eq(1L), eq(2L));
    }

    @Test
    void txCreate_duplicateKeyTranslated() {
        when(handoverMapper.insert(any(DormCheckinHandover.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        DormCheckinHandover handover = new DormCheckinHandover();
        handover.setCompanyId(1L);
        handover.setAllocationId(100L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.create(handover, "创建", operator, "k", "fp"));
        assertEquals("入住交接编号已存在", ex.getMessage());
    }

    @Test
    void txConfirm_casMarksConfirmedOnceDefaultsReceiverToOperator() {
        DormCheckinHandover current = handover(700L, 1L, 100L, 0);
        when(handoverMapper.update(isNull(), any())).thenReturn(1);
        String reason = DormResidenceConstants.DEFAULT_HANDOVER_CONFIRM_REASON;
        realTx.confirm(current, null, reason, operator, "k", "fp-confirm");

        verify(handoverMapper).update(isNull(), any());
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_ALLOCATION),
                eq(100L), eq(DormBaseConstants.BIZ_CHANGE_CONFIRM), anyString(), afterCaptor.capture(),
                eq(reason), eq(2L));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"employeeConfirmed\":1"));
        assertTrue(after.contains("\"receivedBy\":2"));
        assertTrue(after.contains("\"employeeConfirmedAt\":\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormResidenceConstants.BIZ_HANDOVER), eq(700L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("CONFIRMED"),
                eq(DormResidenceConstants.ACTION_CONFIRM), eq(operator), eq(reason));
        verify(idempotencyGuard).record(eq(DormResidenceConstants.BIZ_HANDOVER), eq("k"),
                eq("fp-confirm"), eq(700L), eq(1L), eq(2L));
    }

    @Test
    void txConfirm_alreadyConfirmedOrCasConflictRejected() {
        DormCheckinHandover confirmed = handover(700L, 1L, 100L, 1);
        ServiceException repeat = assertThrows(ServiceException.class,
                () -> realTx.confirm(confirmed, 11L, "确认", operator, "k", "fp"));
        assertEquals("入住交接已确认，不允许重复确认", repeat.getMessage());

        DormCheckinHandover pending = handover(700L, 1L, 100L, 0);
        when(handoverMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> realTx.confirm(pending, null, "确认", operator, "k", "fp"));
        assertTrue(conflict.getMessage().contains("入住交接"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any());
    }
}
