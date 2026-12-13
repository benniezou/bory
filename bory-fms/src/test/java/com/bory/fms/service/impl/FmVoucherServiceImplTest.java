package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.service.ICurrencyService;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmAuxiliaryType;
import com.bory.fms.domain.FmCashFlowItem;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlSubjectAuxRule;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.domain.FmGlVoucherSource;
import com.bory.fms.domain.dto.VoucherDetail;
import com.bory.fms.domain.dto.VoucherSaveRequest;
import com.bory.fms.mapper.FmAuxiliaryItemMapper;
import com.bory.fms.mapper.FmAuxiliaryTypeMapper;
import com.bory.fms.mapper.FmCashFlowItemMapper;
import com.bory.fms.mapper.FmGlSubjectAuxRuleMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.mapper.FmGlVoucherLineAuxMapper;
import com.bory.fms.mapper.FmGlVoucherLineMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import com.bory.fms.mapper.FmGlVoucherSourceMapper;
import com.bory.fms.service.IFmPeriodService;
import com.bory.fms.support.MybatisPlusTestSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 凭证录入校验（借贷平衡/外币开关/必填辅助/行号）与红字冲销的核心行为。
 */
class FmVoucherServiceImplTest
{
    @Mock
    private FmGlVoucherMapper voucherMapper;
    @Mock
    private FmGlVoucherLineMapper lineMapper;
    @Mock
    private FmGlVoucherLineAuxMapper auxMapper;
    @Mock
    private FmGlVoucherSourceMapper sourceMapper;
    @Mock
    private FmGlSubjectMapper subjectMapper;
    @Mock
    private FmGlSubjectAuxRuleMapper subjectAuxRuleMapper;
    @Mock
    private FmCashFlowItemMapper cashFlowItemMapper;
    @Mock
    private FmAuxiliaryItemMapper auxiliaryItemMapper;
    @Mock
    private FmAuxiliaryTypeMapper auxiliaryTypeMapper;
    @Mock
    private IFmPeriodService periodService;
    @Mock
    private ICurrencyService currencyService;
    @Mock
    private BusinessNumberService businessNumberService;
    @Mock
    private VoucherPostingSupport postingSupport;

    @InjectMocks
    private FmVoucherServiceImpl service;

    private FmGlPeriod period;
    private FmGlSubject debitSubject;
    private FmGlSubject creditSubject;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        period = new FmGlPeriod();
        period.setId(10L);
        period.setFiscalYear(2026);
        period.setPeriodNo(2);
        period.setPeriodStatus(FmsConstants.PERIOD_OPEN);
        when(periodService.findByDate(any())).thenReturn(period);

        debitSubject = subject(1001L, "1001", "库存现金");
        creditSubject = subject(2201L, "2201", "短期借款");
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(debitSubject, creditSubject));
        when(subjectAuxRuleMapper.selectList(any())).thenReturn(List.of());
        when(auxMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    void saveRejectsUnbalancedCurrencyTotals()
    {
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("90")));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));
        assertTrue(exception.getMessage().contains("币种 CNY 的借贷合计不相等"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void saveRejectsForeignCurrencyOnLocalOnlySubject()
    {
        VoucherSaveRequest.VoucherLineRequest foreign = line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO);
        foreign.setCurrencyCode("USD");
        foreign.setExchangeRate(new BigDecimal("7.2"));
        VoucherSaveRequest request = request(foreign,
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));
        assertTrue(exception.getMessage().contains("未启用外币核算"));
    }

    @Test
    void saveRejectsMissingRequiredAuxiliary()
    {
        FmGlSubjectAuxRule rule = new FmGlSubjectAuxRule();
        rule.setSubjectId(1001L);
        rule.setAuxiliaryTypeId(9L);
        rule.setRequiredFlag(1);
        when(subjectAuxRuleMapper.selectList(any())).thenReturn(List.of(rule));
        FmAuxiliaryType type = new FmAuxiliaryType();
        type.setId(9L);
        type.setTypeName("部门");
        when(auxiliaryTypeMapper.selectById(9L)).thenReturn(type);

        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));
        assertTrue(exception.getMessage().contains("缺少必填辅助核算【部门】"));
    }

    @Test
    void saveRejectsDuplicatedLineNo()
    {
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(1, 2201L, BigDecimal.ZERO, new BigDecimal("100")));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));
        assertTrue(exception.getMessage().contains("行号"));
        assertTrue(exception.getMessage().contains("重复"));
    }

    @Test
    void saveCreatesDraftWithBusinessDateNumber()
    {
        when(businessNumberService.generate(eq(FmsConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00001");
        doAnswer(invocation -> {
            FmGlVoucher voucher = invocation.getArgument(0);
            voucher.setId(500L);
            return 1;
        }).when(voucherMapper).insert(any(FmGlVoucher.class));
        List<Long> lineIds = List.of(600L, 601L);
        doAnswer(invocation -> {
            FmGlVoucherLine line = invocation.getArgument(0);
            line.setId(lineIds.get(line.getLineNo() - 1));
            return 1;
        }).when(lineMapper).insert(any(FmGlVoucherLine.class));

        Long id = service.save(request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100"))));

        assertEquals(500L, id);
        ArgumentCaptor<Map<String, Object>> contextCaptor = ArgumentCaptor.forClass(Map.class);
        verify(businessNumberService).generate(eq(FmsConstants.NUMBER_VOUCHER), contextCaptor.capture());
        assertEquals(LocalDate.of(2026, 2, 10), contextCaptor.getValue().get("businessDate"));

        ArgumentCaptor<FmGlVoucher> voucherCaptor = ArgumentCaptor.forClass(FmGlVoucher.class);
        verify(voucherMapper).insert(voucherCaptor.capture());
        FmGlVoucher saved = voucherCaptor.getValue();
        assertEquals(FmsConstants.VOUCHER_DRAFT, saved.getStatus());
        assertEquals("PV-202602-00001", saved.getVoucherNo());
        assertEquals(10L, saved.getPeriodId());
        assertEquals(0, new BigDecimal("100.000000").compareTo(saved.getTotalDebit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(saved.getTotalCredit()));

        ArgumentCaptor<FmGlVoucherLine> lineCaptor = ArgumentCaptor.forClass(FmGlVoucherLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(lineCaptor.capture());
        FmGlVoucherLine first = lineCaptor.getAllValues().get(0);
        assertEquals(500L, first.getVoucherId());
        assertEquals(FmsConstants.CURRENCY_CNY, first.getCurrencyCode());
        assertEquals(0, BigDecimal.ONE.compareTo(first.getExchangeRate()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(first.getLocalDebitAmount()));
    }

    @Test
    void postRequiresReviewedStatus()
    {
        FmGlVoucher draft = new FmGlVoucher();
        draft.setId(7L);
        draft.setStatus(FmsConstants.VOUCHER_DRAFT);
        when(voucherMapper.selectById(7L)).thenReturn(draft);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.post(7L));
        assertTrue(exception.getMessage().contains("只有已审核凭证可以过账"));
        verify(postingSupport, never()).post(any(), anyList());
        verify(postingSupport, never()).lockOpenPeriod(any());
    }

    @Test
    void reverseCreatesNegativeLinesAndPostsImmediately()
    {
        FmGlVoucher original = new FmGlVoucher();
        original.setId(7L);
        original.setVoucherNo("PV-202602-00001");
        original.setVoucherDate(LocalDate.of(2026, 2, 10));
        original.setPeriodId(10L);
        original.setVoucherType(FmsConstants.VOUCHER_TYPE_GENERAL);
        original.setStatus(FmsConstants.VOUCHER_POSTED);
        original.setTotalDebit(new BigDecimal("100.000000"));
        original.setTotalCredit(new BigDecimal("100.000000"));
        when(voucherMapper.selectById(7L)).thenReturn(original);
        when(postingSupport.lockOpenPeriod(10L)).thenReturn(period);

        FmGlVoucherLine debitLine = postedLine(600L, 1, 1001L, new BigDecimal("100"), BigDecimal.ZERO);
        FmGlVoucherLine creditLine = postedLine(601L, 2, 2201L, BigDecimal.ZERO, new BigDecimal("100"));
        when(lineMapper.selectList(any())).thenReturn(List.of(debitLine, creditLine));

        when(businessNumberService.generate(eq(FmsConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00002");
        doAnswer(invocation -> {
            FmGlVoucher voucher = invocation.getArgument(0);
            voucher.setId(800L);
            return 1;
        }).when(voucherMapper).insert(any(FmGlVoucher.class));
        List<Long> reversalLineIds = List.of(900L, 901L);
        doAnswer(invocation -> {
            FmGlVoucherLine line = invocation.getArgument(0);
            line.setId(reversalLineIds.get(line.getLineNo() - 1));
            return 1;
        }).when(lineMapper).insert(any(FmGlVoucherLine.class));
        when(voucherMapper.update(any(), any())).thenReturn(1);

        Long reversalId = service.reverse(7L, "录错科目");

        assertEquals(800L, reversalId);
        ArgumentCaptor<FmGlVoucher> voucherCaptor = ArgumentCaptor.forClass(FmGlVoucher.class);
        verify(voucherMapper).insert(voucherCaptor.capture());
        FmGlVoucher reversal = voucherCaptor.getValue();
        assertEquals(FmsConstants.VOUCHER_REVIEWED, reversal.getStatus());
        assertEquals("PV-202602-00002", reversal.getVoucherNo());
        assertEquals(7L, reversal.getReversalVoucherId());
        assertEquals(0, new BigDecimal("-100.000000").compareTo(reversal.getTotalDebit()));
        assertEquals(0, new BigDecimal("-100.000000").compareTo(reversal.getTotalCredit()));
        assertTrue(reversal.getSummary().contains("红字冲销 PV-202602-00001"));
        assertTrue(reversal.getSummary().contains("录错科目"));

        ArgumentCaptor<FmGlVoucherLine> lineCaptor = ArgumentCaptor.forClass(FmGlVoucherLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(lineCaptor.capture());
        FmGlVoucherLine first = lineCaptor.getAllValues().get(0);
        assertEquals(0, new BigDecimal("-100.000000").compareTo(first.getDebitAmount()));
        assertEquals(0, new BigDecimal("-100.000000").compareTo(first.getLocalDebitAmount()));
        assertTrue(first.getSummary().startsWith("红字冲销："));

        verify(postingSupport).ensurePriorPeriodsClosed(period);
        ArgumentCaptor<List<FmGlVoucherLine>> postedLines = ArgumentCaptor.forClass(List.class);
        verify(postingSupport).post(eq(reversal), postedLines.capture());
        assertEquals(2, postedLines.getValue().size());
        // 原凭证必须落到 REVERSED 并回填冲销凭证（CAS 条件更新）
        verify(voucherMapper).update(any(), any());
    }

    @Test
    void selectDetailFillsCashFlowItemDisplayFields()
    {
        FmGlVoucher voucher = new FmGlVoucher();
        voucher.setId(1L);
        voucher.setPeriodId(10L);
        when(voucherMapper.selectById(1L)).thenReturn(voucher);
        when(periodService.selectById(10L)).thenReturn(period);

        FmGlVoucherLine tagged = postedLine(600L, 1, 1001L, new BigDecimal("100"), BigDecimal.ZERO);
        tagged.setVoucherId(1L);
        tagged.setCashFlowItemId(300L);
        FmGlVoucherLine untagged = postedLine(601L, 2, 2201L, BigDecimal.ZERO, new BigDecimal("100"));
        untagged.setVoucherId(1L);
        when(lineMapper.selectList(any())).thenReturn(List.of(tagged, untagged));

        FmCashFlowItem item = new FmCashFlowItem();
        item.setId(300L);
        item.setItemCode("CF01");
        item.setItemName("销售商品收到的现金");
        item.setCashFlowCategory("OPERATING");
        item.setDirection("INFLOW");
        when(cashFlowItemMapper.selectBatchIds(any())).thenReturn(List.of(item));

        VoucherDetail detail = service.selectDetail(1L);

        assertEquals(2, detail.getLines().size());
        FmGlVoucherLine first = detail.getLines().get(0);
        assertEquals("CF01", first.getCashFlowItemCode());
        assertEquals("销售商品收到的现金", first.getCashFlowItemName());
        assertEquals("OPERATING", first.getCashFlowCategory());
        assertEquals("INFLOW", first.getCashFlowDirection());
        assertNull(detail.getLines().get(1).getCashFlowItemCode());
        assertNull(detail.getLines().get(1).getCashFlowItemName());
    }

    private FmGlVoucherLine postedLine(Long id, int lineNo, Long subjectId, BigDecimal debit, BigDecimal credit)
    {
        FmGlVoucherLine line = new FmGlVoucherLine();
        line.setId(id);
        line.setVoucherId(7L);
        line.setLineNo(lineNo);
        line.setSubjectId(subjectId);
        line.setSummary(lineNo == 1 ? "借" : "贷");
        line.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        line.setExchangeRate(BigDecimal.ONE);
        line.setDebitAmount(debit);
        line.setCreditAmount(credit);
        line.setLocalDebitAmount(debit);
        line.setLocalCreditAmount(credit);
        return line;
    }

    private FmGlSubject subject(Long id, String code, String name)
    {
        FmGlSubject subject = new FmGlSubject();
        subject.setId(id);
        subject.setSubjectCode(code);
        subject.setSubjectName(name);
        subject.setEnabled(1);
        subject.setIsLeaf(1);
        subject.setCurrencyCheck(0);
        subject.setCashFlowCheck(0);
        return subject;
    }

    private VoucherSaveRequest request(VoucherSaveRequest.VoucherLineRequest... lines)
    {
        VoucherSaveRequest request = new VoucherSaveRequest();
        request.setVoucherDate(LocalDate.of(2026, 2, 10));
        request.setSummary("计提工资");
        List<VoucherSaveRequest.VoucherLineRequest> lineList = new ArrayList<>(List.of(lines));
        request.setLines(lineList);
        return request;
    }

    private VoucherSaveRequest.VoucherLineRequest line(int lineNo, Long subjectId, BigDecimal debit,
            BigDecimal credit)
    {
        VoucherSaveRequest.VoucherLineRequest line = new VoucherSaveRequest.VoucherLineRequest();
        line.setLineNo(lineNo);
        line.setSubjectId(subjectId);
        line.setDebitAmount(debit);
        line.setCreditAmount(credit);
        return line;
    }

    private VoucherSaveRequest.VoucherSourceRequest source(String sourceSystem, String sourceType,
            Long sourceId, String sourceNo, String sourceKey)
    {
        VoucherSaveRequest.VoucherSourceRequest source = new VoucherSaveRequest.VoucherSourceRequest();
        source.setSourceSystem(sourceSystem);
        source.setSourceType(sourceType);
        source.setSourceId(sourceId);
        source.setSourceNo(sourceNo);
        source.setSourceKey(sourceKey);
        return source;
    }

    /** 走通 createVoucher 的两个最小桩：凭证号与主键回填 */
    private void stubDraftCreate()
    {
        when(businessNumberService.generate(eq(FmsConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00009");
        doAnswer(invocation -> {
            FmGlVoucher voucher = invocation.getArgument(0);
            voucher.setId(900L);
            return 1;
        }).when(voucherMapper).insert(any(FmGlVoucher.class));
        List<Long> lineIds = List.of(910L, 911L);
        doAnswer(invocation -> {
            FmGlVoucherLine line = invocation.getArgument(0);
            line.setId(lineIds.get(line.getLineNo() - 1));
            return 1;
        }).when(lineMapper).insert(any(FmGlVoucherLine.class));
    }

    @Test
    void manualSaveRejectsManagedBusinessSourceType()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source(null, FmsConstants.SOURCE_TYPE_AR_INVOICE, 5L, "AR-202612-00001", null));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("手工凭证不能登记业务单据来源"));
        assertTrue(exception.getMessage().contains("FMS:AR_INVOICE"));
        verify(sourceMapper, never()).insert(any(FmGlVoucherSource.class));
    }

    @Test
    void manualSaveRejectsForeignSourceSystem()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source("ERP", "STOCK_IN", 5L, "SI-2026-001", null));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("手工凭证不能登记业务单据来源"));
        verify(sourceMapper, never()).insert(any(FmGlVoucherSource.class));
    }

    @Test
    void manualSaveRejectsIncompleteSource()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source(null, "MANUAL", 5L, null, null));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("必须同时填写"));
        verify(sourceMapper, never()).insert(any(FmGlVoucherSource.class));
    }

    @Test
    void manualSaveGeneratesSourceKeyOnServerSide()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source(null, "MANUAL", 5L, "MN-2026-001", null));

        service.save(request);

        ArgumentCaptor<FmGlVoucherSource> captor = ArgumentCaptor.forClass(FmGlVoucherSource.class);
        verify(sourceMapper).insert(captor.capture());
        FmGlVoucherSource saved = captor.getValue();
        assertEquals(FmsConstants.SOURCE_SYSTEM, saved.getSourceSystem());
        assertEquals("FMS:MANUAL:MN-2026-001", saved.getSourceKey());
        assertEquals(900L, saved.getVoucherId());
    }

    @Test
    void manualSaveRejectsClientSourceKeyNotMatchingDocument()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source(null, "MANUAL", 5L, "MN-2026-001", "FMS:AR_INVOICE:AR-202612-00002"));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("来源唯一键由服务端生成"));
        verify(sourceMapper, never()).insert(any(FmGlVoucherSource.class));
    }

    @Test
    void businessSaveAcceptsManagedSourceKeyGeneratedOnServerSide()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source(FmsConstants.SOURCE_SYSTEM, FmsConstants.SOURCE_TYPE_AP_INVOICE,
                7L, "AP-202612-00007", null));

        service.saveBusinessVoucher(request);

        ArgumentCaptor<FmGlVoucherSource> captor = ArgumentCaptor.forClass(FmGlVoucherSource.class);
        verify(sourceMapper).insert(captor.capture());
        assertEquals("FMS:AP_INVOICE:AP-202612-00007", captor.getValue().getSourceKey());
    }

}
