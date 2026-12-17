package com.bory.gad.dorm.fee;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.dto.DormBillActionRequest;
import com.bory.gad.dorm.fee.dto.DormBillPaymentRequest;
import com.bory.gad.dorm.fee.dto.DormBillQuery;
import com.bory.gad.dorm.fee.dto.DormBillUpsertRequest;
import com.bory.gad.dorm.fee.mapper.DormBillLineMapper;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.fee.service.impl.DormBillServiceImpl;
import com.bory.gad.dorm.fee.service.impl.DormBillTxService;
import com.bory.gad.dorm.fee.vo.DormBillVO;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 宿舍费用账单守卫：发号 GAD_DORM_BILL 拒绝手工编号、入住分配快照防伪造与可建账状态限制、
 * 账期格式与同分配账期唯一/计费区间不重叠（07.6）、金额 total/paid/outstanding 服务端计算、
 * 状态机 DRAFT→CONFIRMED（确认人≠创建人、至少一条明细、总额=明细合计）→ISSUED→PARTIAL_PAID/PAID、
 * 可作废状态与 PAID/已归集 SYNCED 拦截、业务历史（businessType=BILL）与审计（GAD_DORM_BILL）、
 * 幂等重放与 CAS 冲突。
 */
class DormBillGuardTest extends DormFeeGuardTestBase {

    private DormBillMapper billMapper;

    private DormBillLineMapper lineMapper;

    private DormAllocationMapper allocationMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormBillServiceImpl service;

    @BeforeEach
    void setUp() {
        billMapper = mock(DormBillMapper.class);
        lineMapper = mock(DormBillLineMapper.class);
        allocationMapper = mock(DormAllocationMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormBillTxService realTx = new DormBillTxService(billMapper, businessHistoryService, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new DormBillServiceImpl(realTx, billMapper, lineMapper, allocationMapper,
                idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormFeeConstants.NUMBER_BILL), isNull())).thenReturn("GAD-DB000001");
        when(billMapper.insert(any(DormBill.class))).thenAnswer(invocation -> {
            DormBill entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(allocationMapper.selectById(5001L)).thenReturn(allocation(5001L, 1L, "CHECKED_IN"));
    }

    private static DormAllocation allocation(long id, long companyId, String status) {
        DormAllocation allocation = new DormAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setAllocationNo("ALLOC-001");
        allocation.setEmployeeId(9001L);
        allocation.setEmployeeName("张三");
        allocation.setBuildingId(10L);
        allocation.setRoomId(20L);
        allocation.setBedId(30L);
        allocation.setStatus(status);
        return allocation;
    }

    private static DormBill bill(long id, long companyId, String billStatus) {
        return bill(id, companyId, billStatus, DormFeeConstants.COLLECT_PENDING, null);
    }

    private static DormBill bill(long id, long companyId, String billStatus, String collectStatus, Long expenseId) {
        DormBill bill = new DormBill();
        bill.setId(id);
        bill.setCompanyId(companyId);
        bill.setBillNo("GAD-DB000001");
        bill.setEmployeeId(9001L);
        bill.setEmployeeName("张三");
        bill.setAllocationId(5001L);
        bill.setBuildingId(10L);
        bill.setRoomId(20L);
        bill.setBedId(30L);
        bill.setBillingPeriod("2026-06");
        bill.setBillingStartDate(LocalDate.of(2026, 6, 1));
        bill.setBillingEndDate(LocalDate.of(2026, 6, 30));
        bill.setTotalAmount(new BigDecimal("1200.00"));
        bill.setPaidAmount(new BigDecimal("0.00"));
        bill.setOutstandingAmount(new BigDecimal("1200.00"));
        bill.setCurrencyCode("CNY");
        bill.setBillStatus(billStatus);
        bill.setGad10CollectStatus(collectStatus);
        bill.setGad10ExpenseId(expenseId);
        bill.setRemark("备注");
        bill.setCreatedBy(7L);
        bill.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        bill.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        return bill;
    }

    private static DormBillLine line(long id, long billId, int lineNo, String amount) {
        DormBillLine line = new DormBillLine();
        line.setId(id);
        line.setBillId(billId);
        line.setLineNo(lineNo);
        line.setFeeType("RENT");
        line.setFeeDescription("租金");
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal(amount));
        line.setAmount(new BigDecimal(amount));
        line.setCurrencyCode("CNY");
        return line;
    }

    private static DormBillUpsertRequest billRequest() {
        DormBillUpsertRequest request = new DormBillUpsertRequest();
        request.setCompanyId(1L);
        request.setAllocationId(5001L);
        request.setBillingPeriod(" 2026-06 ");
        request.setBillingStartDate(LocalDate.of(2026, 6, 1));
        request.setBillingEndDate(LocalDate.of(2026, 6, 30));
        request.setTotalAmount(new BigDecimal("1200"));
        request.setPaidAmount(BigDecimal.ZERO);
        request.setCurrencyCode("cny");
        request.setRemark(" 备注 ");
        return request;
    }

    private static DormBillUpsertRequest updateRequest() {
        DormBillUpsertRequest request = billRequest();
        request.setAllocationId(5001L);
        request.setRemark(" 新备注 ");
        request.setBillingPeriod("2026-07");
        request.setBillingStartDate(LocalDate.of(2026, 7, 1));
        request.setBillingEndDate(LocalDate.of(2026, 7, 31));
        request.setTotalAmount(new BigDecimal("1500"));
        request.setPaidAmount(new BigDecimal("200"));
        request.setCurrencyCode("CNY");
        return request;
    }

    private static DormBillActionRequest actionRequest(Long companyId, String reason) {
        DormBillActionRequest request = new DormBillActionRequest();
        request.setCompanyId(companyId);
        request.setReason(reason);
        return request;
    }

    private static DormBillPaymentRequest paymentRequest(Long companyId, String amount, String reason) {
        DormBillPaymentRequest request = new DormBillPaymentRequest();
        request.setCompanyId(companyId);
        request.setPaymentAmount(amount == null ? null : new BigDecimal(amount));
        request.setReason(reason);
        return request;
    }

    @Test
    void create_generatesBillNoFromAllocationSnapshotAndWritesHistoryAudit() {
        DormBillUpsertRequest request = billRequest();
        request.setEmployeeId(9001L);
        request.setEmployeeName(" 张三 ");
        request.setBuildingId(10L);
        request.setRoomId(20L);
        request.setBedId(30L);

        String id = service.create(request, "k");
        assertEquals("2001", id);

        verify(companyScopeResolver, org.mockito.Mockito.atLeastOnce()).assertWritable(2L, 1L);
        verify(numberGenerator).next(DormFeeConstants.NUMBER_BILL, null);
        ArgumentCaptor<DormBill> captor = ArgumentCaptor.forClass(DormBill.class);
        verify(billMapper).insert(captor.capture());
        DormBill saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-DB000001", saved.getBillNo());
        assertEquals(9001L, saved.getEmployeeId());
        assertEquals("张三", saved.getEmployeeName());
        assertEquals(5001L, saved.getAllocationId());
        assertEquals(10L, saved.getBuildingId());
        assertEquals(20L, saved.getRoomId());
        assertEquals(30L, saved.getBedId());
        assertEquals("2026-06", saved.getBillingPeriod());
        assertEquals(LocalDate.of(2026, 6, 1), saved.getBillingStartDate());
        assertEquals(LocalDate.of(2026, 6, 30), saved.getBillingEndDate());
        assertEquals(new BigDecimal("1200.00"), saved.getTotalAmount());
        assertEquals(new BigDecimal("0.00"), saved.getPaidAmount());
        assertEquals(new BigDecimal("1200.00"), saved.getOutstandingAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("备注", saved.getRemark());
        assertEquals("DRAFT", saved.getBillStatus());
        assertEquals("PENDING", saved.getGad10CollectStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_CREATE), isNull(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_BILL_CREATE_REASON), eq(2L));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"billNo\":\"GAD-DB000001\""));
        assertTrue(after.contains("\"employeeName\":\"张三\""));
        assertTrue(after.contains("\"billingPeriod\":\"2026-06\""));
        assertTrue(after.contains("\"billStatus\":\"DRAFT\""));
        assertTrue(after.contains("\"gad10CollectStatus\":\"PENDING\""));
        assertTrue(after.contains("\"totalAmount\":\"1200.00\""));
        assertTrue(after.contains("\"paidAmount\":\"0.00\""));
        assertTrue(after.contains("\"outstandingAmount\":\"1200.00\""));

        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq(DormFeeConstants.ACTION_CREATE),
                eq(operator), eq(DormFeeConstants.DEFAULT_BILL_CREATE_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void create_snapshotDerivedFromAllocationWhenRequestOmitsFields() {
        DormBillUpsertRequest request = billRequest();
        request.setAllocationId(5001L);
        DormAllocation checkedOut = allocation(5001L, 1L, "CHECKED_OUT");
        checkedOut.setEmployeeId(9002L);
        checkedOut.setEmployeeName("李四");
        checkedOut.setBuildingId(11L);
        checkedOut.setRoomId(21L);
        checkedOut.setBedId(31L);
        when(allocationMapper.selectById(5001L)).thenReturn(checkedOut);

        assertEquals("2001", service.create(request, "k"));
        ArgumentCaptor<DormBill> captor = ArgumentCaptor.forClass(DormBill.class);
        verify(billMapper).insert(captor.capture());
        DormBill saved = captor.getValue();
        assertEquals(9002L, saved.getEmployeeId());
        assertEquals("李四", saved.getEmployeeName());
        assertEquals(11L, saved.getBuildingId());
        assertEquals(21L, saved.getRoomId());
        assertEquals(31L, saved.getBedId());
    }

    @Test
    void create_fieldValidationGuards() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        DormBillUpsertRequest missingCompany = billRequest();
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(missingCompany, "k")).getMessage());

        DormBillUpsertRequest manualNo = billRequest();
        manualNo.setBillNo("GAD-DB999999");
        assertEquals("账单编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.create(manualNo, "k")).getMessage());

        DormBillUpsertRequest noAllocation = billRequest();
        noAllocation.setAllocationId(null);
        assertEquals("入住分配ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noAllocation, "k")).getMessage());

        DormBillUpsertRequest noPeriod = billRequest();
        noPeriod.setBillingPeriod(" ");
        assertEquals("账期不能为空", assertThrows(ServiceException.class,
                () -> service.create(noPeriod, "k")).getMessage());

        DormBillUpsertRequest badPeriod = billRequest();
        badPeriod.setBillingPeriod("2026-13");
        assertEquals("账期格式不正确，应为 YYYY-MM：2026-13", assertThrows(ServiceException.class,
                () -> service.create(badPeriod, "k")).getMessage());

        DormBillUpsertRequest shortPeriod = billRequest();
        shortPeriod.setBillingPeriod("2026-6");
        assertEquals("账期格式不正确，应为 YYYY-MM：2026-6", assertThrows(ServiceException.class,
                () -> service.create(shortPeriod, "k")).getMessage());

        DormBillUpsertRequest noStart = billRequest();
        noStart.setBillingStartDate(null);
        assertEquals("计费开始日期不能为空", assertThrows(ServiceException.class,
                () -> service.create(noStart, "k")).getMessage());

        DormBillUpsertRequest noEnd = billRequest();
        noEnd.setBillingEndDate(null);
        assertEquals("计费结束日期不能为空", assertThrows(ServiceException.class,
                () -> service.create(noEnd, "k")).getMessage());

        DormBillUpsertRequest badRange = billRequest();
        badRange.setBillingStartDate(LocalDate.of(2026, 6, 30));
        badRange.setBillingEndDate(LocalDate.of(2026, 6, 1));
        assertEquals("计费结束日期不能早于计费开始日期", assertThrows(ServiceException.class,
                () -> service.create(badRange, "k")).getMessage());

        DormBillUpsertRequest negativeTotal = billRequest();
        negativeTotal.setTotalAmount(new BigDecimal("-1"));
        assertEquals("账单总金额不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeTotal, "k")).getMessage());

        DormBillUpsertRequest negativePaid = billRequest();
        negativePaid.setPaidAmount(new BigDecimal("-1"));
        assertEquals("已支付金额不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativePaid, "k")).getMessage());

        DormBillUpsertRequest paidOverTotal = billRequest();
        paidOverTotal.setTotalAmount(new BigDecimal("100"));
        paidOverTotal.setPaidAmount(new BigDecimal("100.01"));
        assertEquals("已支付金额不能大于账单总金额", assertThrows(ServiceException.class,
                () -> service.create(paidOverTotal, "k")).getMessage());

        DormBillUpsertRequest noCurrency = billRequest();
        noCurrency.setCurrencyCode(" ");
        assertEquals("币种不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCurrency, "k")).getMessage());

        verify(billMapper, never()).insert(any(DormBill.class));
    }

    @Test
    void create_allocationStatusAndForgeryGuards() {
        when(allocationMapper.selectById(5001L)).thenReturn(null);
        assertEquals("入住分配不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());

        when(allocationMapper.selectById(5001L)).thenReturn(allocation(5001L, 2L, "CHECKED_IN"));
        assertEquals("入住分配不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());

        for (String status : List.of("RESERVED", "CANCELLED", "TERMINATED")) {
            when(allocationMapper.selectById(5001L)).thenReturn(allocation(5001L, 1L, status));
            assertEquals("仅已入住(CHECKED_IN)或已退宿(CHECKED_OUT)的入住分配允许创建账单，当前状态：" + status,
                    assertThrows(ServiceException.class, () -> service.create(billRequest(), "k")).getMessage());
        }
        when(allocationMapper.selectById(5001L)).thenReturn(allocation(5001L, 1L, "CHECKED_IN"));

        DormAllocation noEmployee = allocation(5001L, 1L, "CHECKED_IN");
        noEmployee.setEmployeeId(null);
        when(allocationMapper.selectById(5001L)).thenReturn(noEmployee);
        assertEquals("入住分配缺少员工信息，无法创建账单", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());

        DormAllocation noName = allocation(5001L, 1L, "CHECKED_IN");
        noName.setEmployeeName(" ");
        when(allocationMapper.selectById(5001L)).thenReturn(noName);
        assertEquals("入住分配缺少员工姓名，无法创建账单", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());

        DormAllocation noBed = allocation(5001L, 1L, "CHECKED_IN");
        noBed.setBedId(null);
        when(allocationMapper.selectById(5001L)).thenReturn(noBed);
        assertEquals("入住分配缺少楼栋/房间/床位信息，无法创建账单", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());
        when(allocationMapper.selectById(5001L)).thenReturn(allocation(5001L, 1L, "CHECKED_IN"));

        DormBillUpsertRequest wrongEmployee = billRequest();
        wrongEmployee.setEmployeeId(9999L);
        assertEquals("员工ID与入住分配不一致，禁止手工指定", assertThrows(ServiceException.class,
                () -> service.create(wrongEmployee, "k")).getMessage());

        DormBillUpsertRequest wrongName = billRequest();
        wrongName.setEmployeeName(" 李四 ");
        assertEquals("员工姓名与入住分配不一致，禁止手工指定", assertThrows(ServiceException.class,
                () -> service.create(wrongName, "k")).getMessage());

        DormBillUpsertRequest wrongBuilding = billRequest();
        wrongBuilding.setBuildingId(99L);
        assertEquals("楼栋ID与入住分配不一致，禁止手工指定", assertThrows(ServiceException.class,
                () -> service.create(wrongBuilding, "k")).getMessage());

        DormBillUpsertRequest wrongRoom = billRequest();
        wrongRoom.setRoomId(99L);
        assertEquals("房间ID与入住分配不一致，禁止手工指定", assertThrows(ServiceException.class,
                () -> service.create(wrongRoom, "k")).getMessage());

        DormBillUpsertRequest wrongBed = billRequest();
        wrongBed.setBedId(99L);
        assertEquals("床位ID与入住分配不一致，禁止手工指定", assertThrows(ServiceException.class,
                () -> service.create(wrongBed, "k")).getMessage());

        verify(billMapper, never()).insert(any(DormBill.class));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_periodConflictOverlapDuplicateKeyAndReplay() {
        when(billMapper.selectCount(any())).thenReturn(1L, 0L);
        assertEquals("同一入住分配在该账期已存在账单：2026-06", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());
        verify(billMapper, never()).insert(any(DormBill.class));

        when(billMapper.selectCount(any())).thenReturn(0L, 1L);
        assertEquals("同一入住分配在所选计费期间存在重叠账单", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());
        verify(billMapper, never()).insert(any(DormBill.class));

        when(billMapper.selectCount(any())).thenReturn(0L);
        assertEquals("2001", service.create(billRequest(), "k"));
        verify(billMapper, times(1)).insert(any(DormBill.class));

        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(billMapper.insert(any(DormBill.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("同一入住分配在该账期已存在账单", assertThrows(ServiceException.class,
                () -> service.create(billRequest(), "k")).getMessage());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());

        clearInvocations(billMapper, idempotencyGuard, businessHistoryService, auditTrail);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        assertEquals("2001", service.create(billRequest(), "k2"));
        verify(billMapper, never()).insert(any(DormBill.class));
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
    }

    @Test
    void update_onlyDraftImmutableSnapshotCurrencyAndRecalculatesOutstanding() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        DormBillUpsertRequest request = updateRequest();
        service.update(2001L, request, "k");

        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_BILL_UPDATE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"billingPeriod\":\"2026-06\""));
        assertTrue(beforeCaptor.getValue().contains("\"totalAmount\":\"1200.00\""));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"billingPeriod\":\"2026-07\""));
        assertTrue(after.contains("\"billingStartDate\":\"2026-07-01\""));
        assertTrue(after.contains("\"billingEndDate\":\"2026-07-31\""));
        assertTrue(after.contains("\"totalAmount\":\"1500.00\""));
        assertTrue(after.contains("\"paidAmount\":\"200.00\""));
        assertTrue(after.contains("\"outstandingAmount\":\"1300.00\""));
        assertTrue(after.contains("\"remark\":\"新备注\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq(DormFeeConstants.ACTION_UPDATE),
                eq(operator), eq(DormFeeConstants.DEFAULT_BILL_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        DormBillUpsertRequest allocationChange = updateRequest();
        allocationChange.setAllocationId(5002L);
        assertEquals("入住分配不允许修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, allocationChange, "k2")).getMessage());

        DormBillUpsertRequest wrongEmployee = updateRequest();
        wrongEmployee.setEmployeeId(9999L);
        assertEquals("员工ID不允许修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, wrongEmployee, "k2")).getMessage());

        DormBillUpsertRequest wrongName = updateRequest();
        wrongName.setEmployeeName("李四");
        assertEquals("员工姓名不允许修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, wrongName, "k2")).getMessage());

        DormBillUpsertRequest wrongBuilding = updateRequest();
        wrongBuilding.setBuildingId(99L);
        assertEquals("楼栋ID不允许修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, wrongBuilding, "k2")).getMessage());

        DormBillUpsertRequest wrongRoom = updateRequest();
        wrongRoom.setRoomId(99L);
        assertEquals("房间ID不允许修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, wrongRoom, "k2")).getMessage());

        DormBillUpsertRequest wrongBed = updateRequest();
        wrongBed.setBedId(99L);
        assertEquals("床位ID不允许修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, wrongBed, "k2")).getMessage());

        when(lineMapper.selectCount(any())).thenReturn(1L);
        DormBillUpsertRequest currencyChange = updateRequest();
        currencyChange.setCurrencyCode("USD");
        assertEquals("账单已存在费用明细，不允许修改币种", assertThrows(ServiceException.class,
                () -> service.update(2001L, currencyChange, "k2")).getMessage());
        when(lineMapper.selectCount(any())).thenReturn(0L);

        DormBillUpsertRequest paidOverTotal = updateRequest();
        paidOverTotal.setTotalAmount(new BigDecimal("100"));
        paidOverTotal.setPaidAmount(new BigDecimal("500"));
        assertEquals("已支付金额不能大于账单总金额", assertThrows(ServiceException.class,
                () -> service.update(2001L, paidOverTotal, "k2")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        assertEquals("仅草稿(DRAFT)状态的账单可修改，当前状态：CONFIRMED", assertThrows(ServiceException.class,
                () -> service.update(2001L, updateRequest(), "k2")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "VOID"));
        assertEquals("仅草稿(DRAFT)状态的账单可修改，当前状态：VOID", assertThrows(ServiceException.class,
                () -> service.update(2001L, updateRequest(), "k2")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(2001L, updateRequest(), "k2")).getMessage());
    }

    @Test
    void update_guardsReplayOverlapAndCasConflict() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));

        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.update(2001L, null, "k")).getMessage());
        DormBillUpsertRequest missingCompany = updateRequest();
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.update(2001L, missingCompany, "k")).getMessage());
        DormBillUpsertRequest manualNo = updateRequest();
        manualNo.setBillNo("GAD-DB000002");
        assertEquals("账单编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.update(2001L, manualNo, "k")).getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        service.update(2001L, updateRequest(), "k");
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(billMapper.selectCount(any())).thenReturn(1L, 0L);
        assertEquals("同一入住分配在该账期已存在账单：2026-07", assertThrows(ServiceException.class,
                () -> service.update(2001L, updateRequest(), "k2")).getMessage());

        when(billMapper.selectCount(any())).thenReturn(0L, 1L);
        assertEquals("同一入住分配在所选计费期间存在重叠账单", assertThrows(ServiceException.class,
                () -> service.update(2001L, updateRequest(), "k2")).getMessage());

        when(billMapper.selectCount(any())).thenReturn(0L);
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(idempotencyGuard, businessHistoryService, auditTrail);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.update(2001L, updateRequest(), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void confirm_guardsAndWritesConfirmHistoryAudit() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(3001L, 2001L, 1, "700.00"), line(3002L, 2001L, 2, "500.00")));

        service.confirm(1L, 2001L, actionRequest(null, null), "k");

        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_CONFIRM), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_BILL_CONFIRM_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"billStatus\":\"DRAFT\""));
        assertTrue(beforeCaptor.getValue().contains("\"confirmedBy\":null"));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"billStatus\":\"CONFIRMED\""));
        assertTrue(after.contains("\"confirmedBy\":\"2\""));
        assertTrue(after.contains("\"confirmedAt\":"));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CONFIRMED"),
                eq(DormFeeConstants.ACTION_CONFIRM), eq(operator),
                eq(DormFeeConstants.DEFAULT_BILL_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        DormBill createdBySelf = bill(2001L, 1L, "DRAFT");
        createdBySelf.setCreatedBy(2L);
        when(billMapper.selectById(2001L)).thenReturn(createdBySelf);
        assertEquals("确认人不能与账单创建人相同", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        assertEquals("仅草稿(DRAFT)状态的账单可确认，当前状态：CONFIRMED", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of());
        assertEquals("账单至少需要一条费用明细才能确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        when(lineMapper.selectList(any())).thenReturn(List.of(line(3001L, 2001L, 1, "1100.00")));
        assertEquals("账单总金额与费用明细合计金额不一致，请先维护明细", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, actionRequest(2L, null), "k2")).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.confirm(null, 2001L, actionRequest(null, null), "k2")).getMessage());
        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.confirm(1L, null, actionRequest(null, null), "k2")).getMessage());

        clearInvocations(billMapper, idempotencyGuard, businessHistoryService, auditTrail);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        service.confirm(1L, 2001L, actionRequest(null, null), "k2");
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(3001L, 2001L, 1, "1200.00")));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(idempotencyGuard, businessHistoryService, auditTrail);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, actionRequest(null, null), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void issue_guardsAndWritesStatusHistoryAudit() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        service.issue(1L, 2001L, actionRequest(null, "发布账单"), "k");

        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), afterCaptor.capture(),
                eq("发布账单"), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"billStatus\":\"ISSUED\""));
        assertTrue(afterCaptor.getValue().contains("\"issuedAt\":"));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("ISSUED"),
                eq(DormFeeConstants.ACTION_ISSUE), eq(operator), eq("发布账单"));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        assertEquals("仅已确认(CONFIRMED)状态的账单可发布，当前状态：DRAFT", assertThrows(ServiceException.class,
                () -> service.issue(1L, 2001L, actionRequest(null, null), "k2")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED"));
        assertEquals("仅已确认(CONFIRMED)状态的账单可发布，当前状态：ISSUED", assertThrows(ServiceException.class,
                () -> service.issue(1L, 2001L, actionRequest(null, null), "k2")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "CONFIRMED"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.issue(1L, 2001L, actionRequest(null, null), "k2")).getMessage());
        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.issue(1L, 2001L, actionRequest(2L, null), "k2")).getMessage());

        clearInvocations(billMapper, idempotencyGuard, businessHistoryService, auditTrail);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        service.issue(1L, 2001L, actionRequest(null, null), "k2");
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(idempotencyGuard, businessHistoryService, auditTrail);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.issue(1L, 2001L, actionRequest(null, null), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void recordPayment_partialThenFullAndWritesStatusHistoryAudit() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED"));
        service.recordPayment(1L, 2001L, paymentRequest(null, "500", null), "k");

        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_BILL_PAYMENT_REASON), eq(2L));
        String partial = afterCaptor.getValue();
        assertTrue(partial.contains("\"billStatus\":\"PARTIAL_PAID\""));
        assertTrue(partial.contains("\"paidAmount\":\"500.00\""));
        assertTrue(partial.contains("\"outstandingAmount\":\"700.00\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("ISSUED"), eq("PARTIAL_PAID"),
                eq(DormFeeConstants.ACTION_PAYMENT), eq(operator),
                eq(DormFeeConstants.DEFAULT_BILL_PAYMENT_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        DormBill partialBill = bill(2001L, 1L, "PARTIAL_PAID");
        partialBill.setPaidAmount(new BigDecimal("500.00"));
        partialBill.setOutstandingAmount(new BigDecimal("700.00"));
        when(billMapper.selectById(2001L)).thenReturn(partialBill);
        service.recordPayment(1L, 2001L, paymentRequest(1L, "700", "结清"), "k2");

        ArgumentCaptor<String> fullCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), fullCaptor.capture(),
                eq("结清"), eq(2L));
        String full = fullCaptor.getValue();
        assertTrue(full.contains("\"billStatus\":\"PAID\""));
        assertTrue(full.contains("\"paidAmount\":\"1200.00\""));
        assertTrue(full.contains("\"outstandingAmount\":\"0.00\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PARTIAL_PAID"), eq("PAID"),
                eq(DormFeeConstants.ACTION_PAYMENT), eq(operator), eq("结清"));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL), eq("k2"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void recordPayment_guardsReplayAndCasConflict() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, null, "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED"));
        assertEquals("收款金额不能为空", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, null, null), "k")).getMessage());
        assertEquals("收款金额必须大于 0", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, "0", null), "k")).getMessage());
        assertEquals("收款金额必须大于 0", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, "-1", null), "k")).getMessage());
        assertEquals("累计收款金额(1200.01)不能大于账单总金额(1200.00)", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, "1200.01", null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "PAID"));
        assertEquals("账单已支付(PAID)，不允许再登记收款", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, "1", null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "VOID"));
        assertEquals("账单已作废(VOID)，不允许登记收款", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, "1", null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        assertEquals("仅已发布(ISSUED)或部分收款(PARTIAL_PAID)状态的账单允许登记收款，当前状态：DRAFT",
                assertThrows(ServiceException.class,
                        () -> service.recordPayment(1L, 2001L, paymentRequest(null, "1", null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        assertEquals("仅已发布(ISSUED)或部分收款(PARTIAL_PAID)状态的账单允许登记收款，当前状态：CONFIRMED",
                assertThrows(ServiceException.class,
                        () -> service.recordPayment(1L, 2001L, paymentRequest(null, "1", null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "ISSUED"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, "1", null), "k")).getMessage());

        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(2L, "1", null), "k")).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.recordPayment(null, 2001L, paymentRequest(null, "1", null), "k")).getMessage());
        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, null, paymentRequest(null, "1", null), "k")).getMessage());

        clearInvocations(billMapper, idempotencyGuard, businessHistoryService, auditTrail);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        service.recordPayment(1L, 2001L, paymentRequest(null, "500", null), "k2");
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED"));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(idempotencyGuard, businessHistoryService, auditTrail);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.recordPayment(1L, 2001L, paymentRequest(null, "500", null), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void voidBill_guardsAndWritesCancelHistoryAudit() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        service.voidBill(1L, 2001L, actionRequest(null, null), "k");

        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_CANCEL), anyString(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_BILL_VOID_REASON), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"billStatus\":\"VOID\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("VOID"), eq(DormFeeConstants.ACTION_VOID),
                eq(operator), eq(DormFeeConstants.DEFAULT_BILL_VOID_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        DormBill reversedCollect = bill(2001L, 1L, "PARTIAL_PAID", DormFeeConstants.COLLECT_REVERSED, 7001L);
        when(billMapper.selectById(2001L)).thenReturn(reversedCollect);
        service.voidBill(1L, 2001L, actionRequest(1L, "人工作废"), "k2");
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_CANCEL), anyString(), anyString(),
                reasonCaptor.capture(), eq(2L));
        assertEquals("人工作废", reasonCaptor.getValue());
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PARTIAL_PAID"), eq("VOID"),
                eq(DormFeeConstants.ACTION_VOID), eq(operator), eq("人工作废"));

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "VOID"));
        assertEquals("账单已作废(VOID)，不允许重复作废", assertThrows(ServiceException.class,
                () -> service.voidBill(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "PAID"));
        assertEquals("已支付(PAID)的账单不允许作废", assertThrows(ServiceException.class,
                () -> service.voidBill(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED",
                DormFeeConstants.COLLECT_SYNCED, 7001L));
        assertEquals("账单费用已归集(GAD-10 SYNCED)，请先冲销归集后再作废", assertThrows(ServiceException.class,
                () -> service.voidBill(1L, 2001L, actionRequest(null, null), "k2")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.voidBill(1L, 2001L, actionRequest(null, null), "k2")).getMessage());
        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.voidBill(1L, 2001L, actionRequest(2L, null), "k2")).getMessage());

        clearInvocations(billMapper, idempotencyGuard, businessHistoryService, auditTrail);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        service.voidBill(1L, 2001L, actionRequest(null, null), "k2");
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED"));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(idempotencyGuard, businessHistoryService, auditTrail);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.voidBill(1L, 2001L, actionRequest(null, null), "k2"));
        assertTrue(conflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void pageAndDetail_enforceCompanyAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());

        DormBillQuery missingCompany = new DormBillQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());

        DormBillQuery badPeriod = new DormBillQuery();
        badPeriod.setCompanyId(1L);
        badPeriod.setBillingPeriod("2026-6");
        assertEquals("账期格式不正确，应为 YYYY-MM：2026-6", assertThrows(ServiceException.class,
                () -> service.page(badPeriod)).getMessage());

        DormBillQuery badStatus = new DormBillQuery();
        badStatus.setCompanyId(1L);
        badStatus.setBillStatus("x");
        assertEquals("账单状态不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        DormBillQuery badCollect = new DormBillQuery();
        badCollect.setCompanyId(1L);
        badCollect.setGad10CollectStatus("y");
        assertEquals("归集状态不正确：Y", assertThrows(ServiceException.class,
                () -> service.page(badCollect)).getMessage());

        DormBillQuery badEmployee = new DormBillQuery();
        badEmployee.setCompanyId(1L);
        badEmployee.setEmployeeId(0L);
        assertEquals("员工ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badEmployee)).getMessage());

        DormBillQuery query = new DormBillQuery();
        query.setCompanyId(1L);
        query.setEmployeeId(9001L);
        query.setAllocationId(5001L);
        query.setBuildingId(10L);
        query.setRoomId(20L);
        query.setBillingPeriod("2026-06");
        query.setBillStatus("draft");
        query.setGad10CollectStatus("pending");
        query.setKeyword(" 张三 ");
        Page<DormBill> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(bill(2001L, 1L, "DRAFT")));
        when(billMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormBillVO row = result.getRecords().get(0);
        assertEquals("2001", row.getId());
        assertEquals("1", row.getCompanyId());
        assertEquals("GAD-DB000001", row.getBillNo());
        assertEquals("9001", row.getEmployeeId());
        assertEquals("张三", row.getEmployeeName());
        assertEquals("5001", row.getAllocationId());
        assertEquals("10", row.getBuildingId());
        assertEquals("20", row.getRoomId());
        assertEquals("30", row.getBedId());
        assertEquals("2026-06", row.getBillingPeriod());
        assertEquals("2026-06-01", row.getBillingStartDate());
        assertEquals("2026-06-30", row.getBillingEndDate());
        assertEquals("1200.00", row.getTotalAmount());
        assertEquals("0.00", row.getPaidAmount());
        assertEquals("1200.00", row.getOutstandingAmount());
        assertEquals("CNY", row.getCurrencyCode());
        assertEquals("DRAFT", row.getBillStatus());
        assertEquals("PENDING", row.getGad10CollectStatus());
        assertNull(row.getGad10ExpenseId());
        assertNull(row.getIssuedAt());
        assertNull(row.getConfirmedBy());
        assertEquals("7", row.getCreatedBy());
        assertEquals("2026-01-01 09:00:00", row.getCreatedAt());
        verify(billMapper).selectPage(any(), any());

        when(billMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 2001L)).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 2001L)).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        DormBillVO detail = service.detail(1L, 2001L);
        assertEquals("2001", detail.getId());
        assertEquals("GAD-DB000001", detail.getBillNo());
        assertEquals("1200.00", detail.getOutstandingAmount());
        assertEquals("DRAFT", detail.getBillStatus());
    }
}
