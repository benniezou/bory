package com.bory.gad.dorm.fee;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.domain.DormFeeRule;
import com.bory.gad.dorm.fee.dto.DormBillLineQuery;
import com.bory.gad.dorm.fee.dto.DormBillLineReplaceRequest;
import com.bory.gad.dorm.fee.dto.DormBillLineRequest;
import com.bory.gad.dorm.fee.mapper.DormBillLineMapper;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.fee.mapper.DormFeeRuleMapper;
import com.bory.gad.dorm.fee.service.impl.DormBillLineServiceImpl;
import com.bory.gad.dorm.fee.service.impl.DormBillLineTxService;
import com.bory.gad.dorm.fee.vo.DormBillLineVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 宿舍费用账单明细守卫：仅 DRAFT 账单可维护明细、明细公司归属经父账单校验、行号账单内唯一
 * （新增默认最大+1 / 替换默认 1..n 且禁止重复）、收费规则同公司校验、币种必须与账单一致、
 * 数量/单价/金额/日期/快照校验、calculation_snapshot 固化收费规则版本（或手工来源），
 * 每次明细新增/修改/删除/整体替换同事务重算账单 total=Σamount 与 outstanding=total-paid
 * （paid>total 拒绝）、业务历史统一记入 BUSINESS_BILL、审计记入 GAD_DORM_BILL_LINE、
 * 幂等重放与 CAS 冲突。
 */
class DormBillLineGuardTest extends DormFeeGuardTestBase {

    private DormBillLineMapper lineMapper;

    private DormBillMapper billMapper;

    private DormFeeRuleMapper feeRuleMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormBillLineServiceImpl service;

    @BeforeEach
    void setUp() {
        lineMapper = mock(DormBillLineMapper.class);
        billMapper = mock(DormBillMapper.class);
        feeRuleMapper = mock(DormFeeRuleMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormBillLineTxService realTx = new DormBillLineTxService(lineMapper, billMapper,
                businessHistoryService, auditTrail, idempotencyGuard);
        service = new DormBillLineServiceImpl(realTx, lineMapper, billMapper, feeRuleMapper,
                idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(lineMapper.insert(any(DormBillLine.class))).thenAnswer(invocation -> {
            DormBillLine entity = invocation.getArgument(0);
            entity.setId(3001L);
            return 1;
        });
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.delete(any())).thenReturn(1);
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        when(feeRuleMapper.selectById(4001L)).thenReturn(feeRule(4001L, 1L, "ACTIVE"));
    }

    private static DormBill bill(long id, long companyId, String billStatus) {
        return bill(id, companyId, billStatus, "700.00", "100.00", "600.00");
    }

    private static DormBill bill(long id, long companyId, String billStatus,
                                 String total, String paid, String outstanding) {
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
        bill.setTotalAmount(new BigDecimal(total));
        bill.setPaidAmount(new BigDecimal(paid));
        bill.setOutstandingAmount(new BigDecimal(outstanding));
        bill.setCurrencyCode("CNY");
        bill.setBillStatus(billStatus);
        bill.setGad10CollectStatus(DormFeeConstants.COLLECT_PENDING);
        bill.setRemark("备注");
        bill.setCreatedBy(7L);
        bill.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        bill.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        return bill;
    }

    private static DormFeeRule feeRule(long id, long companyId, String status) {
        DormFeeRule rule = new DormFeeRule();
        rule.setId(id);
        rule.setCompanyId(companyId);
        rule.setRuleCode("RENT-001");
        rule.setRuleName("标准租金");
        rule.setFeeType("RENT");
        rule.setBuildingId(10L);
        rule.setRoomTypeId(20L);
        rule.setRoomId(30L);
        rule.setChargeMethod("MONTHLY");
        rule.setUnitPrice(new BigDecimal("1200.00"));
        rule.setUnitCode("月");
        rule.setCurrencyCode("CNY");
        rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rule.setEffectiveTo(LocalDate.of(2026, 12, 31));
        rule.setStatus(status);
        return rule;
    }

    private static DormBillLine line(long id, long billId, int lineNo, String amount) {
        DormBillLine line = new DormBillLine();
        line.setId(id);
        line.setBillId(billId);
        line.setLineNo(lineNo);
        line.setFeeType("RENT");
        line.setFeeRuleId(4001L);
        line.setFeeDescription("6月租金");
        line.setQuantity(BigDecimal.ONE);
        line.setUnitCode("月");
        line.setUnitPrice(new BigDecimal(amount));
        line.setAmount(new BigDecimal(amount));
        line.setCurrencyCode("CNY");
        line.setUsageStartDate(LocalDate.of(2026, 6, 1));
        line.setUsageEndDate(LocalDate.of(2026, 6, 30));
        line.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        return line;
    }

    private static DormBillLineRequest lineRequest(Integer lineNo) {
        DormBillLineRequest request = new DormBillLineRequest();
        request.setCompanyId(1L);
        request.setBillId(2001L);
        request.setLineNo(lineNo);
        request.setFeeType("rent");
        request.setFeeRuleId(4001L);
        request.setFeeDescription(" 6月租金 ");
        request.setQuantity(BigDecimal.ONE);
        request.setUnitCode(" 月 ");
        request.setUnitPrice(new BigDecimal("1200.00"));
        request.setAmount(new BigDecimal("1200.00"));
        request.setCurrencyCode("cny");
        request.setUsageStartDate(LocalDate.of(2026, 6, 1));
        request.setUsageEndDate(LocalDate.of(2026, 6, 30));
        return request;
    }

    private static DormBillLineReplaceRequest replaceRequest(DormBillLineRequest... items) {
        DormBillLineReplaceRequest request = new DormBillLineReplaceRequest();
        request.setCompanyId(1L);
        request.setBillId(2001L);
        request.setItems(items == null ? null : Arrays.asList(items));
        return request;
    }

    @Test
    void add_autoLineNoSnapshotRecalcAndWritesHistoryAudit() {
        DormBill draft = bill(2001L, 1L, "DRAFT", "500.00", "100.00", "400.00");
        when(billMapper.selectById(2001L)).thenReturn(draft);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(3002L, 2001L, 2, "500.00")));

        String id = service.add(lineRequest(null), "k");
        assertEquals("3001", id);
        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);

        ArgumentCaptor<DormBillLine> insertCaptor = ArgumentCaptor.forClass(DormBillLine.class);
        verify(lineMapper).insert(insertCaptor.capture());
        DormBillLine inserted = insertCaptor.getValue();
        assertEquals(2001L, inserted.getBillId());
        assertEquals(3, inserted.getLineNo());
        assertEquals("RENT", inserted.getFeeType());
        assertEquals(4001L, inserted.getFeeRuleId());
        assertEquals("6月租金", inserted.getFeeDescription());
        assertEquals(BigDecimal.ONE, inserted.getQuantity());
        assertEquals("月", inserted.getUnitCode());
        assertEquals(new BigDecimal("1200.00"), inserted.getUnitPrice());
        assertEquals(new BigDecimal("1200.00"), inserted.getAmount());
        assertEquals("CNY", inserted.getCurrencyCode());
        assertEquals(LocalDate.of(2026, 6, 1), inserted.getUsageStartDate());
        assertEquals(LocalDate.of(2026, 6, 30), inserted.getUsageEndDate());
        assertNotNull(inserted.getCreatedAt());
        String snapshot = inserted.getCalculationSnapshot();
        assertNotNull(snapshot);
        assertTrue(snapshot.contains("\"source\":\"FEE_RULE\""));
        assertTrue(snapshot.contains("\"ruleCode\":\"RENT-001\""));
        assertTrue(snapshot.contains("\"feeType\":\"RENT\""));
        assertTrue(snapshot.contains("\"unitPrice\":\"1200.00\""));
        assertTrue(snapshot.contains("\"capturedAt\":"));

        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_LINE_ADD_REASON), eq(2L));
        String before = beforeCaptor.getValue();
        assertTrue(before.contains("\"totalAmount\":\"500.00\""));
        assertTrue(before.contains("\"outstandingAmount\":\"400.00\""));
        assertTrue(before.contains("\"lineNo\":2"));
        assertFalse(before.contains("\"lineId\":\"3001\""));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"totalAmount\":\"1700.00\""));
        assertTrue(after.contains("\"outstandingAmount\":\"1600.00\""));
        assertTrue(after.contains("\"lines\":"));
        assertTrue(after.contains("\"lineId\":\"3001\""));
        assertTrue(after.contains("\"lineNo\":3"));
        assertTrue(after.contains("\"amount\":\"1200.00\""));

        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL_LINE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq(DormFeeConstants.ACTION_ADD),
                eq(operator), eq(DormFeeConstants.DEFAULT_LINE_ADD_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL_LINE), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));
    }

    @Test
    void add_lineNoDuplicateAndFieldValidationGuards() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.add(null, "k")).getMessage());

        DormBillLineRequest missingCompany = lineRequest(null);
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.add(missingCompany, "k")).getMessage());

        DormBillLineRequest missingBill = lineRequest(null);
        missingBill.setBillId(null);
        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.add(missingBill, "k")).getMessage());

        DormBillLineRequest badLineNo = lineRequest(0);
        assertEquals("费用明细行号必须大于 0", assertThrows(ServiceException.class,
                () -> service.add(badLineNo, "k")).getMessage());

        DormBillLineRequest badFeeType = lineRequest(null);
        badFeeType.setFeeType("FOOD");
        assertEquals("收费类型不正确：FOOD", assertThrows(ServiceException.class,
                () -> service.add(badFeeType, "k")).getMessage());

        DormBillLineRequest blankFeeType = lineRequest(null);
        blankFeeType.setFeeType(" ");
        assertEquals("收费类型不能为空", assertThrows(ServiceException.class,
                () -> service.add(blankFeeType, "k")).getMessage());

        DormBillLineRequest badRuleId = lineRequest(null);
        badRuleId.setFeeRuleId(0L);
        assertEquals("收费规则ID格式不正确", assertThrows(ServiceException.class,
                () -> service.add(badRuleId, "k")).getMessage());

        DormBillLineRequest badQuantity = lineRequest(null);
        badQuantity.setQuantity(BigDecimal.ZERO);
        assertEquals("计费数量必须大于 0", assertThrows(ServiceException.class,
                () -> service.add(badQuantity, "k")).getMessage());

        DormBillLineRequest badUnitPrice = lineRequest(null);
        badUnitPrice.setUnitPrice(new BigDecimal("-1"));
        assertEquals("单价不能为负数", assertThrows(ServiceException.class,
                () -> service.add(badUnitPrice, "k")).getMessage());

        DormBillLineRequest missingAmount = lineRequest(null);
        missingAmount.setAmount(null);
        assertEquals("金额不能为空", assertThrows(ServiceException.class,
                () -> service.add(missingAmount, "k")).getMessage());

        DormBillLineRequest negativeAmount = lineRequest(null);
        negativeAmount.setAmount(new BigDecimal("-1"));
        assertEquals("金额不能为负数", assertThrows(ServiceException.class,
                () -> service.add(negativeAmount, "k")).getMessage());

        DormBillLineRequest missingCurrency = lineRequest(null);
        missingCurrency.setCurrencyCode(" ");
        assertEquals("币种不能为空", assertThrows(ServiceException.class,
                () -> service.add(missingCurrency, "k")).getMessage());

        DormBillLineRequest badDates = lineRequest(null);
        badDates.setUsageStartDate(LocalDate.of(2026, 6, 30));
        badDates.setUsageEndDate(LocalDate.of(2026, 6, 1));
        assertEquals("使用结束日期不能早于使用开始日期", assertThrows(ServiceException.class,
                () -> service.add(badDates, "k")).getMessage());

        DormBillLineRequest badSnapshot = lineRequest(null);
        badSnapshot.setCalculationSnapshot("{bad");
        assertEquals("计算依据快照格式不正确", assertThrows(ServiceException.class,
                () -> service.add(badSnapshot, "k")).getMessage());

        DormBillLineRequest hugeSnapshot = lineRequest(null);
        hugeSnapshot.setCalculationSnapshot("{\"a\":\"" + "x".repeat(8000) + "\"}");
        assertEquals("计算依据快照超长，最多 8000 字符", assertThrows(ServiceException.class,
                () -> service.add(hugeSnapshot, "k")).getMessage());

        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertEquals("费用明细行号已存在：1", assertThrows(ServiceException.class,
                () -> service.add(lineRequest(1), "k")).getMessage());
        when(lineMapper.selectCount(any())).thenReturn(0L);

        verify(lineMapper, never()).insert(any(DormBillLine.class));
    }

    @Test
    void add_manualSnapshotDefaultsAndZeroAmount() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "0.00", "0.00", "0.00"));

        DormBillLineRequest manual = lineRequest(5);
        manual.setFeeRuleId(null);
        manual.setCalculationSnapshot("{\"basis\":\"manual\"}");
        manual.setUnitPrice(null);
        manual.setAmount(BigDecimal.ZERO);
        manual.setFeeDescription(" 手工费用 ");
        assertEquals("3001", service.add(manual, "k"));

        DormBillLineRequest derived = lineRequest(null);
        derived.setFeeRuleId(null);
        derived.setFeeType("other");
        derived.setAmount(new BigDecimal("10"));
        derived.setUnitPrice(null);
        derived.setUnitCode(" 次 ");
        assertEquals("3001", service.add(derived, "k2"));

        ArgumentCaptor<DormBillLine> captor = ArgumentCaptor.forClass(DormBillLine.class);
        verify(lineMapper, times(2)).insert(captor.capture());
        DormBillLine first = captor.getAllValues().get(0);
        assertEquals("{\"basis\":\"manual\"}", first.getCalculationSnapshot());
        assertEquals("手工费用", first.getFeeDescription());
        assertEquals(5, first.getLineNo());
        assertEquals(BigDecimal.ONE, first.getQuantity());
        assertEquals(BigDecimal.ZERO, first.getUnitPrice());
        assertEquals(0, BigDecimal.ZERO.compareTo(first.getAmount()));

        DormBillLine second = captor.getAllValues().get(1);
        assertEquals(1, second.getLineNo());
        assertEquals("OTHER", second.getFeeType());
        assertEquals("次", second.getUnitCode());
        assertNull(second.getFeeRuleId());
        String snapshot = second.getCalculationSnapshot();
        assertNotNull(snapshot);
        assertTrue(snapshot.contains("\"source\":\"MANUAL\""));
        assertFalse(snapshot.contains("\"rule\":"));
        assertTrue(snapshot.contains("\"amount\":\"10\""));
    }

    @Test
    void add_parentEditableCurrencyAndRuleGuards() {
        doThrow(new ServiceException("无权操作该公司数据"))
                .when(companyScopeResolver).assertWritable(2L, 1L);
        assertEquals("无权操作该公司数据", assertThrows(ServiceException.class,
                () -> service.add(lineRequest(null), "k")).getMessage());
        doNothing().when(companyScopeResolver).assertWritable(2L, 1L);

        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.add(lineRequest(null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.add(lineRequest(null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        assertEquals("仅草稿(DRAFT)状态的账单允许维护费用明细，当前状态：CONFIRMED",
                assertThrows(ServiceException.class, () -> service.add(lineRequest(null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "PAID"));
        assertEquals("仅草稿(DRAFT)状态的账单允许维护费用明细，当前状态：PAID",
                assertThrows(ServiceException.class, () -> service.add(lineRequest(null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));

        when(feeRuleMapper.selectById(4001L)).thenReturn(null);
        assertEquals("收费规则不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.add(lineRequest(null), "k")).getMessage());
        when(feeRuleMapper.selectById(4001L)).thenReturn(feeRule(4001L, 2L, "ACTIVE"));
        assertEquals("收费规则不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.add(lineRequest(null), "k")).getMessage());
        when(feeRuleMapper.selectById(4001L)).thenReturn(feeRule(4001L, 1L, "ACTIVE"));

        DormBillLineRequest usd = lineRequest(null);
        usd.setCurrencyCode("USD");
        assertEquals("费用明细币种必须与账单币种一致", assertThrows(ServiceException.class,
                () -> service.add(usd, "k")).getMessage());

        when(feeRuleMapper.selectById(4001L)).thenReturn(feeRule(4001L, 1L, "INACTIVE"));
        when(billMapper.update(isNull(), any())).thenReturn(1);
        service.add(lineRequest(null), "k");
        verify(lineMapper, times(1)).insert(any(DormBillLine.class));
    }

    @Test
    void add_recalcGuardsCasDuplicateKeyAndReplay() {
        DormBillLineRequest request = lineRequest(null);
        request.setAmount(new BigDecimal("50.00"));

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "100.00", "100.00", "0.00"));
        assertEquals("已支付金额大于费用明细合计金额，无法更新账单金额", assertThrows(ServiceException.class,
                () -> service.add(request, "k")).getMessage());
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "0.00", "0.00", "0.00"));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(billMapper, lineMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.insert(any(DormBillLine.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("费用明细行号已存在", assertThrows(ServiceException.class,
                () -> service.add(request, "k")).getMessage());

        clearInvocations(lineMapper, idempotencyGuard, billMapper, businessHistoryService, auditTrail);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(3001L);
        assertEquals("3001", service.add(request, "k2"));
        verify(lineMapper, never()).insert(any(DormBillLine.class));
        verify(billMapper, never()).update(any(), any());
    }

    @Test
    void update_recalculatesAndPreservesCurrentLineNoWhenOmitted() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "500.00", "100.00", "400.00"));
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 2001L, 1, "500.00"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(3001L, 2001L, 1, "500.00"), line(3002L, 2001L, 2, "200.00")));

        DormBillLineRequest request = lineRequest(3);
        request.setFeeType("service");
        request.setFeeDescription(" 服务费 ");
        request.setQuantity(new BigDecimal("2"));
        request.setUnitPrice(new BigDecimal("300.00"));
        request.setAmount(new BigDecimal("600.00"));
        service.update(3001L, request, "k");

        verify(lineMapper).update(isNull(), any());
        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_LINE_UPDATE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"totalAmount\":\"500.00\""));
        assertTrue(beforeCaptor.getValue().contains("\"lineNo\":1"));
        assertTrue(beforeCaptor.getValue().contains("\"feeDescription\":\"6月租金\""));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"totalAmount\":\"800.00\""));
        assertTrue(after.contains("\"outstandingAmount\":\"700.00\""));
        assertTrue(after.contains("\"lineNo\":3"));
        assertTrue(after.contains("\"feeDescription\":\"服务费\""));
        assertTrue(after.contains("\\\"source\\\":\\\"FEE_RULE\\\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL_LINE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq(DormFeeConstants.ACTION_UPDATE),
                eq(operator), eq(DormFeeConstants.DEFAULT_LINE_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL_LINE), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));

        clearInvocations(lineMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        DormBillLineRequest keepLineNo = lineRequest(null);
        keepLineNo.setFeeType("RENT");
        keepLineNo.setFeeDescription("6月租金");
        keepLineNo.setAmount(new BigDecimal("600.00"));
        service.update(3001L, keepLineNo, "k2");
        verify(lineMapper).update(isNull(), any());
        ArgumentCaptor<String> keepCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), anyString(), keepCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_LINE_UPDATE_REASON), eq(2L));
        assertTrue(keepCaptor.getValue().contains("\"lineNo\":1"));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL_LINE), eq("k2"), anyString(),
                eq(3001L), eq(1L), eq(2L));
    }

    @Test
    void update_guardsReplayDuplicateAndCas() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "500.00", "100.00", "400.00"));
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 2001L, 1, "500.00"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(3001L, 2001L, 1, "500.00"), line(3002L, 2001L, 2, "200.00")));

        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.update(3001L, null, "k")).getMessage());
        DormBillLineRequest missingCompany = lineRequest(null);
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.update(3001L, missingCompany, "k")).getMessage());
        assertEquals("费用明细ID不能为空", assertThrows(ServiceException.class,
                () -> service.update(null, lineRequest(null), "k")).getMessage());

        DormBillLineRequest wrongBill = lineRequest(null);
        wrongBill.setBillId(2002L);
        assertEquals("费用明细所属账单不允许修改", assertThrows(ServiceException.class,
                () -> service.update(3001L, wrongBill, "k")).getMessage());

        when(lineMapper.selectById(3001L)).thenReturn(null);
        assertEquals("费用明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(3001L, lineRequest(null), "k")).getMessage());
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 2001L, 1, "500.00"));

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("费用明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(3001L, lineRequest(null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        assertEquals("仅草稿(DRAFT)状态的账单允许维护费用明细，当前状态：CONFIRMED",
                assertThrows(ServiceException.class,
                        () -> service.update(3001L, lineRequest(null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "500.00", "100.00", "400.00"));

        when(feeRuleMapper.selectById(4001L)).thenReturn(feeRule(4001L, 2L, "ACTIVE"));
        assertEquals("收费规则不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(3001L, lineRequest(null), "k")).getMessage());
        when(feeRuleMapper.selectById(4001L)).thenReturn(feeRule(4001L, 1L, "ACTIVE"));

        DormBillLineRequest usd = lineRequest(null);
        usd.setCurrencyCode("USD");
        assertEquals("费用明细币种必须与账单币种一致", assertThrows(ServiceException.class,
                () -> service.update(3001L, usd, "k")).getMessage());

        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertEquals("费用明细行号已存在：3", assertThrows(ServiceException.class,
                () -> service.update(3001L, lineRequest(3), "k")).getMessage());
        when(lineMapper.selectCount(any())).thenReturn(0L);

        clearInvocations(lineMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(3001L);
        service.update(3001L, lineRequest(3), "k2");
        verify(lineMapper, never()).update(any(), any());
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(lineMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException lineConflict = assertThrows(ServiceException.class,
                () -> service.update(3001L, lineRequest(3), "k2"));
        assertTrue(lineConflict.getMessage().contains("费用明细已被他人修改或删除，请刷新后重试"));
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());

        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.update(3001L, lineRequest(3), "k2"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void delete_recalculatesAndWritesHistoryAudit() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 2001L, 1, "500.00"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(3001L, 2001L, 1, "500.00"), line(3002L, 2001L, 2, "200.00")));

        service.delete(1L, 3001L, "k");

        verify(lineMapper).delete(any());
        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_LINE_DELETE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"lineId\":\"3001\""));
        assertTrue(beforeCaptor.getValue().contains("\"totalAmount\":\"700.00\""));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"totalAmount\":\"200.00\""));
        assertTrue(after.contains("\"outstandingAmount\":\"100.00\""));
        assertTrue(after.contains("\"lineId\":\"3002\""));
        assertFalse(after.contains("\"lineId\":\"3001\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL_LINE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq(DormFeeConstants.ACTION_DELETE),
                eq(operator), eq(DormFeeConstants.DEFAULT_LINE_DELETE_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL_LINE), eq("k"), anyString(),
                eq(3001L), eq(1L), eq(2L));
    }

    @Test
    void delete_guardsReplayAndCas() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.delete(null, 3001L, "k")).getMessage());
        assertEquals("费用明细ID不能为空", assertThrows(ServiceException.class,
                () -> service.delete(1L, null, "k")).getMessage());

        when(lineMapper.selectById(3001L)).thenReturn(null);
        assertEquals("费用明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.delete(1L, 3001L, "k")).getMessage());
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 2001L, 1, "500.00"));

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("费用明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.delete(1L, 3001L, "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        assertEquals("仅草稿(DRAFT)状态的账单允许维护费用明细，当前状态：CONFIRMED",
                assertThrows(ServiceException.class, () -> service.delete(1L, 3001L, "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(3001L, 2001L, 1, "500.00"), line(3002L, 2001L, 2, "200.00")));
        when(lineMapper.delete(any())).thenReturn(0);
        ServiceException lineConflict = assertThrows(ServiceException.class,
                () -> service.delete(1L, 3001L, "k"));
        assertTrue(lineConflict.getMessage().contains("费用明细已被他人修改或删除，请刷新后重试"));
        verify(billMapper, never()).update(any(), any());

        clearInvocations(lineMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(3001L);
        service.delete(1L, 3001L, "k2");
        verify(lineMapper, never()).delete(any());
        verify(billMapper, never()).update(any(), any());
    }

    @Test
    void replace_defaultLineNosAndRecalculatesAllLines() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(3001L, 2001L, 9, "999.00")));
        AtomicLong sequence = new AtomicLong(3000L);
        when(lineMapper.insert(any(DormBillLine.class))).thenAnswer(invocation -> {
            DormBillLine entity = invocation.getArgument(0);
            entity.setId(sequence.incrementAndGet());
            return 1;
        });

        DormBillLineRequest rent = lineRequest(null);
        rent.setFeeDescription(" 租金 ");
        rent.setUnitPrice(new BigDecimal("500.00"));
        rent.setAmount(new BigDecimal("500.00"));

        DormBillLineRequest serviceItem = lineRequest(null);
        serviceItem.setFeeType("service");
        serviceItem.setFeeRuleId(null);
        serviceItem.setFeeDescription(" 服务 ");
        serviceItem.setUnitPrice(null);
        serviceItem.setAmount(new BigDecimal("200.00"));
        serviceItem.setCurrencyCode("CNY");

        int replaced = service.replace(replaceRequest(rent, serviceItem), "k");
        assertEquals(2, replaced);

        verify(lineMapper).delete(any());
        ArgumentCaptor<DormBillLine> insertCaptor = ArgumentCaptor.forClass(DormBillLine.class);
        verify(lineMapper, times(2)).insert(insertCaptor.capture());
        assertEquals(1, insertCaptor.getAllValues().get(0).getLineNo());
        assertEquals("租金", insertCaptor.getAllValues().get(0).getFeeDescription());
        assertEquals(2, insertCaptor.getAllValues().get(1).getLineNo());
        assertEquals("服务", insertCaptor.getAllValues().get(1).getFeeDescription());
        assertEquals(BigDecimal.ZERO, insertCaptor.getAllValues().get(1).getUnitPrice());
        assertTrue(insertCaptor.getAllValues().get(0).getCalculationSnapshot().contains("\"source\":\"FEE_RULE\""));
        assertTrue(insertCaptor.getAllValues().get(1).getCalculationSnapshot().contains("\"source\":\"MANUAL\""));

        verify(billMapper).update(isNull(), any());
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_LINE_REPLACE_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"lineNo\":9"));
        assertTrue(beforeCaptor.getValue().contains("\"totalAmount\":\"700.00\""));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"totalAmount\":\"700.00\""));
        assertTrue(after.contains("\"outstandingAmount\":\"600.00\""));
        assertTrue(after.contains("\"lineId\":\"3001\""));
        assertTrue(after.contains("\"lineId\":\"3002\""));
        assertTrue(after.contains("\"lineNo\":1"));
        assertTrue(after.contains("\"lineNo\":2"));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL_LINE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq(DormFeeConstants.ACTION_REPLACE),
                eq(operator), eq(DormFeeConstants.DEFAULT_LINE_REPLACE_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_BILL_LINE), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void replace_guardsReplayDuplicateKeyAndCas() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.replace(null, "k")).getMessage());
        DormBillLineReplaceRequest missingCompany = replaceRequest(lineRequest(null));
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.replace(missingCompany, "k")).getMessage());
        DormBillLineReplaceRequest missingBill = replaceRequest(lineRequest(null));
        missingBill.setBillId(null);
        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.replace(missingBill, "k")).getMessage());

        DormBillLineReplaceRequest nullItem = replaceRequest();
        nullItem.setItems(Arrays.asList((DormBillLineRequest) null));
        assertEquals("费用明细不能为空", assertThrows(ServiceException.class,
                () -> service.replace(nullItem, "k")).getMessage());

        DormBillLineRequest wrongBill = lineRequest(null);
        wrongBill.setBillId(2002L);
        assertEquals("费用明细所属账单不允许修改", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(wrongBill), "k")).getMessage());

        assertEquals("费用明细行号重复：1", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(lineRequest(1), lineRequest(1)), "k")).getMessage());

        DormBillLineRequest badType = lineRequest(null);
        badType.setFeeType("FOOD");
        assertEquals("收费类型不正确：FOOD", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(badType), "k")).getMessage());

        DormBillLineRequest usd = lineRequest(null);
        usd.setCurrencyCode("USD");
        assertEquals("费用明细币种必须与账单币种一致", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(usd), "k")).getMessage());

        DormBillLineRequest unknownRule = lineRequest(null);
        unknownRule.setFeeRuleId(4999L);
        assertEquals("收费规则不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(unknownRule), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(lineRequest(null)), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(lineRequest(null)), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED"));
        assertEquals("仅草稿(DRAFT)状态的账单允许维护费用明细，当前状态：CONFIRMED",
                assertThrows(ServiceException.class,
                        () -> service.replace(replaceRequest(lineRequest(null)), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "100.00", "100.00", "0.00"));
        DormBillLineReplaceRequest empty = replaceRequest();
        assertEquals("已支付金额大于费用明细合计金额，无法更新账单金额", assertThrows(ServiceException.class,
                () -> service.replace(empty, "k")).getMessage());
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        clearInvocations(lineMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        when(lineMapper.selectCount(any())).thenReturn(2L);
        assertEquals(2, service.replace(replaceRequest(lineRequest(null)), "k2"));
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(DormBillLine.class));
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(billMapper, lineMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(lineRequest(null)), "k2"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.insert(any(DormBillLine.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("费用明细行号已存在", assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(lineRequest(null)), "k2")).getMessage());
    }

    @Test
    void pageAndDetail_enforceCompanyAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());

        DormBillLineQuery missingCompany = new DormBillLineQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());

        DormBillLineQuery missingBill = new DormBillLineQuery();
        missingBill.setCompanyId(1L);
        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.page(missingBill)).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        DormBillLineQuery crossCompany = new DormBillLineQuery();
        crossCompany.setCompanyId(1L);
        crossCompany.setBillId(2001L);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.page(crossCompany)).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));

        DormBillLineQuery badType = new DormBillLineQuery();
        badType.setCompanyId(1L);
        badType.setBillId(2001L);
        badType.setFeeType("FOOD");
        assertEquals("收费类型不正确：FOOD", assertThrows(ServiceException.class,
                () -> service.page(badType)).getMessage());

        DormBillLineQuery badRule = new DormBillLineQuery();
        badRule.setCompanyId(1L);
        badRule.setBillId(2001L);
        badRule.setFeeRuleId(0L);
        assertEquals("收费规则ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badRule)).getMessage());

        DormBillLineQuery query = new DormBillLineQuery();
        query.setCompanyId(1L);
        query.setBillId(2001L);
        query.setFeeType("rent");
        query.setFeeRuleId(4001L);
        query.setKeyword(" 6月 ");
        Page<DormBillLine> page = new Page<>(1, 10, 1);
        DormBillLine row = line(3001L, 2001L, 1, "500.00");
        row.setUnitPrice(new BigDecimal("1200.00"));
        row.setCalculationSnapshot("{\"source\":\"MANUAL\"}");
        page.setRecords(List.of(row));
        when(lineMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormBillLineVO vo = result.getRecords().get(0);
        assertEquals("3001", vo.getId());
        assertEquals("2001", vo.getBillId());
        assertEquals(1, vo.getLineNo());
        assertEquals("RENT", vo.getFeeType());
        assertEquals("4001", vo.getFeeRuleId());
        assertEquals("6月租金", vo.getFeeDescription());
        assertEquals("1", vo.getQuantity());
        assertEquals("月", vo.getUnitCode());
        assertEquals("1200.00", vo.getUnitPrice());
        assertEquals("500.00", vo.getAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("2026-06-01", vo.getUsageStartDate());
        assertEquals("2026-06-30", vo.getUsageEndDate());
        assertEquals("{\"source\":\"MANUAL\"}", vo.getCalculationSnapshot());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());

        when(lineMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 3001L)).getMessage());
        assertEquals("费用明细ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        when(lineMapper.selectById(3001L)).thenReturn(null);
        assertEquals("费用明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 3001L)).getMessage());
        when(lineMapper.selectById(3001L)).thenReturn(line(3001L, 2001L, 1, "500.00"));
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "DRAFT"));
        assertEquals("费用明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 3001L)).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT"));
        DormBillLineVO detail = service.detail(1L, 3001L);
        assertEquals("3001", detail.getId());
        assertEquals("6月租金", detail.getFeeDescription());
        assertEquals("500.00", detail.getAmount());
    }
}
