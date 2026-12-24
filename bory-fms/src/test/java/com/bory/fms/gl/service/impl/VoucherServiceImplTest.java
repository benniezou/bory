package com.bory.fms.gl.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.service.ICurrencyService;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.base.domain.AuxiliaryType;
import com.bory.fms.base.domain.CashFlowItem;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlSubjectAuxRule;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.domain.GlVoucherSource;
import com.bory.fms.gl.domain.dto.VoucherDetail;
import com.bory.fms.gl.domain.dto.VoucherSaveRequest;
import com.bory.fms.base.mapper.AuxiliaryItemMapper;
import com.bory.fms.base.mapper.AuxiliaryTypeMapper;
import com.bory.fms.base.mapper.CashFlowItemMapper;
import com.bory.fms.gl.mapper.GlSubjectAuxRuleMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherLineAuxMapper;
import com.bory.fms.gl.mapper.GlVoucherLineMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import com.bory.fms.gl.mapper.GlVoucherSourceMapper;
import com.bory.fms.gl.service.IPeriodService;
import com.bory.fms.support.MybatisPlusTestSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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

import com.bory.fms.gl.support.VoucherPostingSupport;
/**
 * 凭证录入校验（借贷平衡/外币开关/必填辅助/行号）与红字冲销的核心行为。
 */
class VoucherServiceImplTest
{
    @Mock
    private GlVoucherMapper voucherMapper;
    @Mock
    private GlVoucherLineMapper lineMapper;
    @Mock
    private GlVoucherLineAuxMapper auxMapper;
    @Mock
    private GlVoucherSourceMapper sourceMapper;
    @Mock
    private GlSubjectMapper subjectMapper;
    @Mock
    private GlSubjectAuxRuleMapper subjectAuxRuleMapper;
    @Mock
    private CashFlowItemMapper cashFlowItemMapper;
    @Mock
    private AuxiliaryItemMapper auxiliaryItemMapper;
    @Mock
    private AuxiliaryTypeMapper auxiliaryTypeMapper;
    @Mock
    private IPeriodService periodService;
    @Mock
    private ICurrencyService currencyService;
    @Mock
    private BusinessNumberService businessNumberService;
    @Mock
    private VoucherPostingSupport postingSupport;

    @InjectMocks
    private VoucherServiceImpl service;

    private GlPeriod period;
    private GlSubject debitSubject;
    private GlSubject creditSubject;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        period = new GlPeriod();
        period.setId(10L);
        period.setFiscalYear(2026);
        period.setPeriodNo(2);
        period.setPeriodStatus(FinanceConstants.PERIOD_OPEN);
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
        verify(voucherMapper, never()).insert(any(GlVoucher.class));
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
        GlSubjectAuxRule rule = new GlSubjectAuxRule();
        rule.setSubjectId(1001L);
        rule.setAuxiliaryTypeId(9L);
        rule.setRequiredFlag(1);
        when(subjectAuxRuleMapper.selectList(any())).thenReturn(List.of(rule));
        AuxiliaryType type = new AuxiliaryType();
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
        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00001");
        doAnswer(invocation -> {
            GlVoucher voucher = invocation.getArgument(0);
            voucher.setId(500L);
            return 1;
        }).when(voucherMapper).insert(any(GlVoucher.class));
        List<Long> lineIds = List.of(600L, 601L);
        doAnswer(invocation -> {
            GlVoucherLine line = invocation.getArgument(0);
            line.setId(lineIds.get(line.getLineNo() - 1));
            return 1;
        }).when(lineMapper).insert(any(GlVoucherLine.class));

        Long id = service.save(request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100"))));

        assertEquals(500L, id);
        ArgumentCaptor<Map<String, Object>> contextCaptor = ArgumentCaptor.forClass(Map.class);
        verify(businessNumberService).generate(eq(FinanceConstants.NUMBER_VOUCHER), contextCaptor.capture());
        assertEquals(LocalDate.of(2026, 2, 10), contextCaptor.getValue().get("businessDate"));

        ArgumentCaptor<GlVoucher> voucherCaptor = ArgumentCaptor.forClass(GlVoucher.class);
        verify(voucherMapper).insert(voucherCaptor.capture());
        GlVoucher saved = voucherCaptor.getValue();
        assertEquals(FinanceConstants.VOUCHER_DRAFT, saved.getStatus());
        assertEquals("PV-202602-00001", saved.getVoucherNo());
        assertEquals(10L, saved.getPeriodId());
        assertEquals(0, new BigDecimal("100.000000").compareTo(saved.getTotalDebit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(saved.getTotalCredit()));

        ArgumentCaptor<GlVoucherLine> lineCaptor = ArgumentCaptor.forClass(GlVoucherLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(lineCaptor.capture());
        GlVoucherLine first = lineCaptor.getAllValues().get(0);
        assertEquals(500L, first.getVoucherId());
        assertEquals(FinanceConstants.CURRENCY_CNY, first.getCurrencyCode());
        assertEquals(0, BigDecimal.ONE.compareTo(first.getExchangeRate()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(first.getLocalDebitAmount()));
    }

    @Test
    void postRequiresReviewedStatus()
    {
        GlVoucher draft = new GlVoucher();
        draft.setId(7L);
        draft.setStatus(FinanceConstants.VOUCHER_DRAFT);
        when(voucherMapper.selectById(7L)).thenReturn(draft);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.post(7L));
        assertTrue(exception.getMessage().contains("只有已审核凭证可以过账"));
        verify(postingSupport, never()).post(any(), anyList());
        verify(postingSupport, never()).lockOpenPeriod(any());
    }

    @Test
    void reverseCreatesNegativeLinesAndPostsImmediately()
    {
        GlVoucher original = new GlVoucher();
        original.setId(7L);
        original.setVoucherNo("PV-202602-00001");
        original.setVoucherDate(LocalDate.of(2026, 2, 10));
        original.setPeriodId(10L);
        original.setVoucherType(FinanceConstants.VOUCHER_TYPE_GENERAL);
        original.setStatus(FinanceConstants.VOUCHER_POSTED);
        original.setTotalDebit(new BigDecimal("100.000000"));
        original.setTotalCredit(new BigDecimal("100.000000"));
        when(voucherMapper.selectById(7L)).thenReturn(original);
        when(postingSupport.lockOpenPeriod(10L)).thenReturn(period);

        GlVoucherLine debitLine = postedLine(600L, 1, 1001L, new BigDecimal("100"), BigDecimal.ZERO);
        GlVoucherLine creditLine = postedLine(601L, 2, 2201L, BigDecimal.ZERO, new BigDecimal("100"));
        when(lineMapper.selectList(any())).thenReturn(List.of(debitLine, creditLine));

        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00002");
        doAnswer(invocation -> {
            GlVoucher voucher = invocation.getArgument(0);
            voucher.setId(800L);
            return 1;
        }).when(voucherMapper).insert(any(GlVoucher.class));
        List<Long> reversalLineIds = List.of(900L, 901L);
        doAnswer(invocation -> {
            GlVoucherLine line = invocation.getArgument(0);
            line.setId(reversalLineIds.get(line.getLineNo() - 1));
            return 1;
        }).when(lineMapper).insert(any(GlVoucherLine.class));
        when(voucherMapper.update(any(), any())).thenReturn(1);

        Long reversalId = service.reverse(7L, "录错科目");

        assertEquals(800L, reversalId);
        ArgumentCaptor<GlVoucher> voucherCaptor = ArgumentCaptor.forClass(GlVoucher.class);
        verify(voucherMapper).insert(voucherCaptor.capture());
        GlVoucher reversal = voucherCaptor.getValue();
        assertEquals(FinanceConstants.VOUCHER_REVIEWED, reversal.getStatus());
        assertEquals("PV-202602-00002", reversal.getVoucherNo());
        assertEquals(7L, reversal.getReversalVoucherId());
        assertEquals(0, new BigDecimal("-100.000000").compareTo(reversal.getTotalDebit()));
        assertEquals(0, new BigDecimal("-100.000000").compareTo(reversal.getTotalCredit()));
        assertTrue(reversal.getSummary().contains("红字冲销 PV-202602-00001"));
        assertTrue(reversal.getSummary().contains("录错科目"));

        ArgumentCaptor<GlVoucherLine> lineCaptor = ArgumentCaptor.forClass(GlVoucherLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(lineCaptor.capture());
        GlVoucherLine first = lineCaptor.getAllValues().get(0);
        assertEquals(0, new BigDecimal("-100.000000").compareTo(first.getDebitAmount()));
        assertEquals(0, new BigDecimal("-100.000000").compareTo(first.getLocalDebitAmount()));
        assertTrue(first.getSummary().startsWith("红字冲销："));

        verify(postingSupport).ensurePriorPeriodsClosed(period);
        ArgumentCaptor<List<GlVoucherLine>> postedLines = ArgumentCaptor.forClass(List.class);
        verify(postingSupport).post(eq(reversal), postedLines.capture());
        assertEquals(2, postedLines.getValue().size());
        // 原凭证必须落到 REVERSED 并回填冲销凭证（CAS 条件更新）
        verify(voucherMapper).update(any(), any());
    }

    @Test
    void selectDetailFillsCashFlowItemDisplayFields()
    {
        GlVoucher voucher = new GlVoucher();
        voucher.setId(1L);
        voucher.setPeriodId(10L);
        when(voucherMapper.selectById(1L)).thenReturn(voucher);
        when(periodService.selectById(10L)).thenReturn(period);

        GlVoucherLine tagged = postedLine(600L, 1, 1001L, new BigDecimal("100"), BigDecimal.ZERO);
        tagged.setVoucherId(1L);
        tagged.setCashFlowItemId(300L);
        GlVoucherLine untagged = postedLine(601L, 2, 2201L, BigDecimal.ZERO, new BigDecimal("100"));
        untagged.setVoucherId(1L);
        when(lineMapper.selectList(any())).thenReturn(List.of(tagged, untagged));

        CashFlowItem item = new CashFlowItem();
        item.setId(300L);
        item.setItemCode("CF01");
        item.setItemName("销售商品收到的现金");
        item.setCashFlowCategory("OPERATING");
        item.setDirection("INFLOW");
        when(cashFlowItemMapper.selectBatchIds(any())).thenReturn(List.of(item));

        VoucherDetail detail = service.selectDetail(1L);

        assertEquals(2, detail.getLines().size());
        GlVoucherLine first = detail.getLines().get(0);
        assertEquals("CF01", first.getCashFlowItemCode());
        assertEquals("销售商品收到的现金", first.getCashFlowItemName());
        assertEquals("OPERATING", first.getCashFlowCategory());
        assertEquals("INFLOW", first.getCashFlowDirection());
        assertNull(detail.getLines().get(1).getCashFlowItemCode());
        assertNull(detail.getLines().get(1).getCashFlowItemName());
    }

    /**
     * N-213：编辑时不带来源，来源关系行必须原样保留（连带保住 `uk_voucher_source_key` 的幂等占位）。
     * 「不带来源」是常态而不是异常分支：唯一的编辑表单 edit.vue:365-388 的 buildPayload
     * 从不提交 source，而修复前 selectDetail 也从不回显来源，调用方拿不到也就无法回传。
     * 凭证头 `source_type`/`source_id` 不在这里断言：`applyHeader` 传的是 null，
     * 而 `updateById` 走 MyBatis-Plus 默认 NOT_NULL 策略会跳过 null 列（见 UpdateFieldUtils 的三态约定），
     * 头表列从来没被这次编辑抹掉过——真正丢的只有关系行。
     */
    @Test
    void updateWithoutSourceKeepsBusinessTraceability()
    {
        GlVoucher existing = new GlVoucher();
        existing.setId(5L);
        existing.setVoucherNo("PV-202602-00005");
        existing.setPeriodId(10L);
        existing.setVoucherType(FinanceConstants.VOUCHER_TYPE_GENERAL);
        existing.setStatus(FinanceConstants.VOUCHER_DRAFT);
        existing.setSourceType("STOCK_RECEIPT");
        existing.setSourceId(88L);
        existing.setVersion(3);
        when(voucherMapper.selectById(5L)).thenReturn(existing);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(voucherMapper.updateById(any(GlVoucher.class))).thenReturn(1);

        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setId(5L);
        request.setVersion(3);
        service.save(request);

        verify(sourceMapper, never()).delete(any());
        verify(sourceMapper, never()).insert(any(GlVoucherSource.class));
        verify(voucherMapper).updateById(any(GlVoucher.class));
    }

    /** N-213：带来源编辑仍走「先删后建」，保值改动不能把正常的来源重建也一起放过 */
    @Test
    void updateWithSourceStillRebuildsTraceabilityRow()
    {
        GlVoucher existing = new GlVoucher();
        existing.setId(6L);
        existing.setPeriodId(10L);
        existing.setVoucherType(FinanceConstants.VOUCHER_TYPE_GENERAL);
        existing.setStatus(FinanceConstants.VOUCHER_DRAFT);
        existing.setVersion(1);
        when(voucherMapper.selectById(6L)).thenReturn(existing);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(voucherMapper.updateById(any(GlVoucher.class))).thenReturn(1);
        when(sourceMapper.selectCount(any())).thenReturn(0L);

        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setId(6L);
        request.setVersion(1);
        VoucherSaveRequest.VoucherSourceRequest source = new VoucherSaveRequest.VoucherSourceRequest();
        source.setSourceType("MANUAL_DOC");
        source.setSourceId(66L);
        source.setSourceNo("MD-2026-001");
        request.setSource(source);
        service.save(request);

        verify(sourceMapper).delete(any());
        ArgumentCaptor<GlVoucherSource> captor = ArgumentCaptor.forClass(GlVoucherSource.class);
        verify(sourceMapper).insert(captor.capture());
        assertEquals("FMS:MANUAL_DOC:MD-2026-001", captor.getValue().getSourceKey());
        assertEquals(6L, captor.getValue().getVoucherId());
    }

    /** N-213：详情必须回显来源，否则追溯断链在界面上不可见，调用方也无从回传 */
    @Test
    void selectDetailExposesSourceRowsForAudit()
    {
        GlVoucher voucher = new GlVoucher();
        voucher.setId(5L);
        voucher.setPeriodId(10L);
        voucher.setSourceType("STOCK_RECEIPT");
        voucher.setSourceId(88L);
        when(voucherMapper.selectById(5L)).thenReturn(voucher);
        when(periodService.selectById(10L)).thenReturn(period);
        when(lineMapper.selectList(any())).thenReturn(List.of());

        GlVoucherSource source = new GlVoucherSource();
        source.setVoucherId(5L);
        source.setSourceSystem("ERP");
        source.setSourceType("STOCK_RECEIPT");
        source.setSourceId(88L);
        source.setSourceNo("SR-2026-001");
        source.setSourceKey("ERP:STOCK_RECEIPT:SR-2026-001");
        when(sourceMapper.selectList(any())).thenReturn(List.of(source));

        VoucherDetail detail = service.selectDetail(5L);

        assertNotNull(detail.getSources(), "详情必须回显来源，否则追溯断链在界面上不可见");
        assertEquals(1, detail.getSources().size());
        assertEquals("ERP:STOCK_RECEIPT:SR-2026-001", detail.getSources().get(0).getSourceKey());
    }

    /** N-214：重复红冲必须在任何写入之前被拒（VoucherServiceImpl:270-273 此前零锚点） */
    @Test
    void reverseRejectsVoucherThatAlreadyHasAReversal()
    {
        GlVoucher original = new GlVoucher();
        original.setId(7L);
        original.setVoucherNo("PV-202602-00001");
        original.setVoucherDate(LocalDate.of(2026, 2, 10));
        original.setPeriodId(10L);
        original.setVoucherType(FinanceConstants.VOUCHER_TYPE_GENERAL);
        original.setStatus(FinanceConstants.VOUCHER_POSTED);
        original.setReversalVoucherId(9L);
        when(voucherMapper.selectById(7L)).thenReturn(original);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.reverse(7L, "二冲"));

        assertTrue(exception.getMessage().contains("不能重复冲销"), exception.getMessage());
        verify(postingSupport, never()).lockOpenPeriod(any());
        verify(voucherMapper, never()).insert(any(GlVoucher.class));
        verify(postingSupport, never()).post(any(GlVoucher.class), anyList());
    }

    /**
     * N-214：原凭证状态 CAS 命中 0 行必须报错（VoucherServiceImpl:352-355 此前零锚点）。
     * 同时钉住现行时序：反向凭证的 post 发生在原凭证回写之前，所以这条 CAS 是唯一兜底；
     * 若将来改成「先占位再 post」，这里的 post 断言要同步改写而不是删掉。
     */
    @Test
    void reverseFailsWhenOriginalStatusCasMatchesNoRows()
    {
        GlVoucher original = new GlVoucher();
        original.setId(7L);
        original.setVoucherNo("PV-202602-00001");
        original.setVoucherDate(LocalDate.of(2026, 2, 10));
        original.setPeriodId(10L);
        original.setVoucherType(FinanceConstants.VOUCHER_TYPE_GENERAL);
        original.setStatus(FinanceConstants.VOUCHER_POSTED);
        original.setTotalDebit(new BigDecimal("100.000000"));
        original.setTotalCredit(new BigDecimal("100.000000"));
        when(voucherMapper.selectById(7L)).thenReturn(original);
        when(postingSupport.lockOpenPeriod(10L)).thenReturn(period);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                postedLine(600L, 1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                postedLine(601L, 2, 2201L, BigDecimal.ZERO, new BigDecimal("100"))));
        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00002");
        doAnswer(invocation -> {
            invocation.getArgument(0, GlVoucher.class).setId(800L);
            return 1;
        }).when(voucherMapper).insert(any(GlVoucher.class));
        when(voucherMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.reverse(7L, "并发"));

        assertTrue(exception.getMessage().contains("冲销失败"), exception.getMessage());
        verify(postingSupport).post(any(GlVoucher.class), anyList());
    }

    private GlVoucherLine postedLine(Long id, int lineNo, Long subjectId, BigDecimal debit, BigDecimal credit)
    {
        GlVoucherLine line = new GlVoucherLine();
        line.setId(id);
        line.setVoucherId(7L);
        line.setLineNo(lineNo);
        line.setSubjectId(subjectId);
        line.setSummary(lineNo == 1 ? "借" : "贷");
        line.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        line.setExchangeRate(BigDecimal.ONE);
        line.setDebitAmount(debit);
        line.setCreditAmount(credit);
        line.setLocalDebitAmount(debit);
        line.setLocalCreditAmount(credit);
        return line;
    }

    private GlSubject subject(Long id, String code, String name)
    {
        GlSubject subject = new GlSubject();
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
        when(businessNumberService.generate(eq(FinanceConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00009");
        doAnswer(invocation -> {
            GlVoucher voucher = invocation.getArgument(0);
            voucher.setId(900L);
            return 1;
        }).when(voucherMapper).insert(any(GlVoucher.class));
        List<Long> lineIds = List.of(910L, 911L);
        doAnswer(invocation -> {
            GlVoucherLine line = invocation.getArgument(0);
            line.setId(lineIds.get(line.getLineNo() - 1));
            return 1;
        }).when(lineMapper).insert(any(GlVoucherLine.class));
    }

    @Test
    void manualSaveRejectsManagedBusinessSourceType()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source(null, FinanceConstants.SOURCE_TYPE_AR_INVOICE, 5L, "AR-202612-00001", null));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("手工凭证不能登记业务单据来源"));
        assertTrue(exception.getMessage().contains("FMS:AR_INVOICE"));
        verify(sourceMapper, never()).insert(any(GlVoucherSource.class));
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
        verify(sourceMapper, never()).insert(any(GlVoucherSource.class));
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
        verify(sourceMapper, never()).insert(any(GlVoucherSource.class));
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

        ArgumentCaptor<GlVoucherSource> captor = ArgumentCaptor.forClass(GlVoucherSource.class);
        verify(sourceMapper).insert(captor.capture());
        GlVoucherSource saved = captor.getValue();
        assertEquals(FinanceConstants.SOURCE_SYSTEM, saved.getSourceSystem());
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
        verify(sourceMapper, never()).insert(any(GlVoucherSource.class));
    }

    @Test
    void businessSaveAcceptsManagedSourceKeyGeneratedOnServerSide()
    {
        stubDraftCreate();
        VoucherSaveRequest request = request(
                line(1, 1001L, new BigDecimal("100"), BigDecimal.ZERO),
                line(2, 2201L, BigDecimal.ZERO, new BigDecimal("100")));
        request.setSource(source(FinanceConstants.SOURCE_SYSTEM, FinanceConstants.SOURCE_TYPE_AP_INVOICE,
                7L, "AP-202612-00007", null));

        service.saveBusinessVoucher(request);

        ArgumentCaptor<GlVoucherSource> captor = ArgumentCaptor.forClass(GlVoucherSource.class);
        verify(sourceMapper).insert(captor.capture());
        assertEquals("FMS:AP_INVOICE:AP-202612-00007", captor.getValue().getSourceKey());
    }

}
