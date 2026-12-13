package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmCashFlowItem;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.domain.FmGlVoucherRule;
import com.bory.fms.domain.FmGlVoucherSource;
import com.bory.fms.domain.FmGlVoucherTemplate;
import com.bory.fms.domain.dto.VoucherGenerateCommand;
import com.bory.fms.mapper.FmCashFlowItemMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.mapper.FmGlVoucherLineMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import com.bory.fms.mapper.FmGlVoucherRuleMapper;
import com.bory.fms.mapper.FmGlVoucherSourceMapper;
import com.bory.fms.mapper.FmGlVoucherTemplateMapper;
import com.bory.fms.service.IFmPeriodService;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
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
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模板驱动凭证生成：成功路径（借贷平衡/DRAFT/sourceKey）、幂等、模板缺失、不平衡、
 * 全零、停用模板过滤、停用科目拒绝。
 */
class FmVoucherGenerateServiceImplTest
{
    private static final Long VOUCHER_ID = 500L;
    private static final Long PERIOD_ID = 10L;
    private static final Long STOCK_SUBJECT_ID = 1001L;
    private static final Long PAYABLE_SUBJECT_ID = 2201L;
    private static final String SOURCE_KEY = "ERP:STOCK_IN:SI-2026-001";

    @Mock
    private FmGlVoucherTemplateMapper templateMapper;
    @Mock
    private FmGlVoucherRuleMapper ruleMapper;
    @Mock
    private FmGlSubjectMapper subjectMapper;
    @Mock
    private FmCashFlowItemMapper cashFlowItemMapper;
    @Mock
    private FmGlVoucherMapper voucherMapper;
    @Mock
    private FmGlVoucherLineMapper lineMapper;
    @Mock
    private FmGlVoucherSourceMapper sourceMapper;
    @Mock
    private IFmPeriodService periodService;
    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private FmVoucherGenerateServiceImpl service;

    private FmGlVoucherTemplate template;
    private FmGlSubject stockSubject;
    private FmGlSubject payableSubject;

    @BeforeAll
    static void initTableInfo()
    {
        // 纯单测没有 Spring 容器，LambdaQueryWrapper 解析列名依赖 TableInfo 静态缓存
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FmGlVoucher.class);
        TableInfoHelper.initTableInfo(assistant, FmGlVoucherTemplate.class);
        TableInfoHelper.initTableInfo(assistant, FmGlVoucherRule.class);
        TableInfoHelper.initTableInfo(assistant, FmGlVoucherSource.class);
        TableInfoHelper.initTableInfo(assistant, FmGlPeriod.class);
    }

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        FmGlPeriod period = new FmGlPeriod();
        period.setId(PERIOD_ID);
        period.setFiscalYear(2026);
        period.setPeriodNo(2);
        period.setPeriodStatus(FmsConstants.PERIOD_OPEN);
        period.setStartDate(LocalDate.of(2026, 2, 1));
        period.setEndDate(LocalDate.of(2026, 2, 28));
        when(periodService.findByDate(any())).thenReturn(period);

        template = new FmGlVoucherTemplate();
        template.setId(700L);
        template.setTemplateCode("T-STOCK-IN");
        template.setTemplateName("库存入库凭证");
        template.setSourceSystem("ERP");
        template.setSourceType("STOCK_IN");
        template.setEnabled(1);

        stockSubject = subject(STOCK_SUBJECT_ID, "1001", "原材料", 1);
        payableSubject = subject(PAYABLE_SUBJECT_ID, "2201", "应付账款", 1);
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(stockSubject, payableSubject));
        when(sourceMapper.selectOne(any())).thenReturn(null);
    }

    @Test
    void generateCreatesBalancedDraftWithSourceKey()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", "入库金额 {amount}"),
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        when(businessNumberService.generate(eq(FmsConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00001");
        doAnswer(invocation -> {
            FmGlVoucher voucher = invocation.getArgument(0);
            voucher.setId(VOUCHER_ID);
            return 1;
        }).when(voucherMapper).insert(any(FmGlVoucher.class));
        List<Long> lineIds = List.of(600L, 601L);
        doAnswer(invocation -> {
            FmGlVoucherLine line = invocation.getArgument(0);
            line.setId(lineIds.get(line.getLineNo() - 1));
            return 1;
        }).when(lineMapper).insert(any(FmGlVoucherLine.class));

        Long voucherId = service.generate(command(new BigDecimal("100")));

        assertEquals(VOUCHER_ID, voucherId);
        ArgumentCaptor<Map<String, Object>> contextCaptor = ArgumentCaptor.forClass(Map.class);
        verify(businessNumberService).generate(eq(FmsConstants.NUMBER_VOUCHER), contextCaptor.capture());
        assertEquals(LocalDate.of(2026, 2, 10), contextCaptor.getValue().get("businessDate"));

        ArgumentCaptor<FmGlVoucher> voucherCaptor = ArgumentCaptor.forClass(FmGlVoucher.class);
        verify(voucherMapper).insert(voucherCaptor.capture());
        FmGlVoucher saved = voucherCaptor.getValue();
        assertEquals(FmsConstants.VOUCHER_DRAFT, saved.getStatus());
        assertEquals("PV-202602-00001", saved.getVoucherNo());
        assertEquals(PERIOD_ID, saved.getPeriodId());
        assertEquals("STOCK_IN", saved.getSourceType());
        assertEquals(Long.valueOf(99L), saved.getSourceId());
        assertEquals(0, new BigDecimal("100.000000").compareTo(saved.getTotalDebit()));
        assertEquals(0, new BigDecimal("100.000000").compareTo(saved.getTotalCredit()));

        ArgumentCaptor<FmGlVoucherLine> lineCaptor = ArgumentCaptor.forClass(FmGlVoucherLine.class);
        verify(lineMapper, times(2)).insert(lineCaptor.capture());
        FmGlVoucherLine debitLine = lineCaptor.getAllValues().get(0);
        assertEquals(VOUCHER_ID, debitLine.getVoucherId());
        assertEquals(1, debitLine.getLineNo());
        assertEquals(STOCK_SUBJECT_ID, debitLine.getSubjectId());
        assertEquals(0, new BigDecimal("100.000000").compareTo(debitLine.getLocalDebitAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(debitLine.getCreditAmount()));
        assertEquals("入库金额 100", debitLine.getSummary());
        FmGlVoucherLine creditLine = lineCaptor.getAllValues().get(1);
        assertEquals(2, creditLine.getLineNo());
        assertEquals(PAYABLE_SUBJECT_ID, creditLine.getSubjectId());
        assertEquals(0, new BigDecimal("100.000000").compareTo(creditLine.getLocalCreditAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(creditLine.getDebitAmount()));

        ArgumentCaptor<FmGlVoucherSource> sourceCaptor = ArgumentCaptor.forClass(FmGlVoucherSource.class);
        verify(sourceMapper).insert(sourceCaptor.capture());
        FmGlVoucherSource source = sourceCaptor.getValue();
        assertEquals(VOUCHER_ID, source.getVoucherId());
        assertEquals(SOURCE_KEY, source.getSourceKey());
        assertEquals("ERP", source.getSourceSystem());
        assertEquals("SI-2026-001", source.getSourceNo());
    }

    @Test
    void generateReturnsExistingVoucherWhenSourceKeyBelongsToSameDocument()
    {
        when(sourceMapper.selectOne(any())).thenReturn(ownedSource(999L));
        when(voucherMapper.selectById(999L)).thenReturn(ownedVoucher(999L, FmsConstants.VOUCHER_DRAFT, "100"));

        Long voucherId = service.generate(command(new BigDecimal("100")));

        assertEquals(999L, voucherId);
        verify(templateMapper, never()).selectList(any());
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
        verify(sourceMapper, never()).insert(any(FmGlVoucherSource.class));
        verify(businessNumberService, never()).generate(anyString(), anyMap());
    }

    @Test
    void generateRejectsSourceKeyOwnedByAnotherDocument()
    {
        FmGlVoucherSource foreign = ownedSource(999L);
        foreign.setSourceId(12345L);
        when(sourceMapper.selectOne(any())).thenReturn(foreign);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));

        assertTrue(exception.getMessage().contains("来源单据ID"));
        verify(templateMapper, never()).selectList(any());
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsSourceKeyFromAnotherBusinessType()
    {
        FmGlVoucherSource foreign = ownedSource(999L);
        foreign.setSourceSystem("FMS");
        foreign.setSourceType("AR_INVOICE");
        when(sourceMapper.selectOne(any())).thenReturn(foreign);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));

        assertTrue(exception.getMessage().contains("FMS:AR_INVOICE"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsSourceKeyWithoutLinkedVoucher()
    {
        when(sourceMapper.selectOne(any())).thenReturn(ownedSource(999L));
        when(voucherMapper.selectById(999L)).thenReturn(null);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));

        assertTrue(exception.getMessage().contains("已不存在"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsSourceKeyLinkedToPostedVoucher()
    {
        when(sourceMapper.selectOne(any())).thenReturn(ownedSource(999L));
        when(voucherMapper.selectById(999L))
                .thenReturn(ownedVoucher(999L, FmsConstants.VOUCHER_POSTED, "100"));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));

        assertTrue(exception.getMessage().contains("不是可背书的草稿"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsSourceKeyWhoseHeaderPointsToAnotherDocument()
    {
        when(sourceMapper.selectOne(any())).thenReturn(ownedSource(999L));
        FmGlVoucher voucher = ownedVoucher(999L, FmsConstants.VOUCHER_REVIEWED, "100");
        voucher.setSourceId(4242L);
        when(voucherMapper.selectById(999L)).thenReturn(voucher);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));

        assertTrue(exception.getMessage().contains("凭证头来源"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsSourceKeyWhoseAmountDiffersFromDocument()
    {
        when(sourceMapper.selectOne(any())).thenReturn(ownedSource(999L));
        when(voucherMapper.selectById(999L)).thenReturn(ownedVoucher(999L, FmsConstants.VOUCHER_DRAFT, "0.01"));
        VoucherGenerateCommand withAmount = command(new BigDecimal("100"));
        withAmount.setExpectedAmount(new BigDecimal("100"));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(withAmount));

        assertTrue(exception.getMessage().contains("单据金额"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsCreatedVoucherNotMatchingDocumentAmount()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null),
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        when(businessNumberService.generate(eq(FmsConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00001");
        VoucherGenerateCommand withAmount = command(new BigDecimal("100"));
        withAmount.setExpectedAmount(new BigDecimal("88"));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(withAmount));

        assertTrue(exception.getMessage().contains("来源单据金额"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
        verify(businessNumberService, never()).generate(anyString(), anyMap());
    }

    private FmGlVoucherSource ownedSource(Long voucherId)
    {
        FmGlVoucherSource source = new FmGlVoucherSource();
        source.setVoucherId(voucherId);
        source.setSourceSystem("ERP");
        source.setSourceType("STOCK_IN");
        source.setSourceId(99L);
        source.setSourceNo("SI-2026-001");
        source.setSourceKey(SOURCE_KEY);
        source.setIsDeleted(0);
        return source;
    }

    private FmGlVoucher ownedVoucher(Long voucherId, String status, String totalDebit)
    {
        FmGlVoucher voucher = new FmGlVoucher();
        voucher.setId(voucherId);
        voucher.setStatus(status);
        voucher.setSourceType("STOCK_IN");
        voucher.setSourceId(99L);
        voucher.setTotalDebit(new BigDecimal(totalDebit));
        voucher.setTotalCredit(new BigDecimal(totalDebit));
        voucher.setIsDeleted(0);
        return voucher;
    }

    @Test
    void generateRejectsMissingTemplate()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));
        assertTrue(exception.getMessage().contains("未配置启用的凭证模板"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsUnbalancedTotals()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null),
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount - 10", null)));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));
        assertTrue(exception.getMessage().contains("借贷合计不相等"));
        verify(businessNumberService, never()).generate(anyString(), anyMap());
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsAllZeroAmounts()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null),
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(BigDecimal.ZERO)));
        assertTrue(exception.getMessage().contains("全部为 0"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
        verify(sourceMapper, never()).insert(any(FmGlVoucherSource.class));
    }

    @Test
    void templateLookupFiltersEnabledAndOrdersByCode()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of());

        assertThrows(ServiceException.class, () -> service.generate(command(new BigDecimal("100"))));

        ArgumentCaptor<Wrapper<FmGlVoucherTemplate>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(templateMapper).selectList(captor.capture());
        String segment = captor.getValue().getSqlSegment();
        assertTrue(segment.contains("enabled"), "模板查询必须过滤 enabled = 1");
        assertTrue(segment.contains("template_code"), "多模板命中时按 templateCode 升序保证确定性");
        assertNotNull(segment);
    }

    @Test
    void generateRejectsDisabledSubject()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null),
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        FmGlSubject disabled = subject(PAYABLE_SUBJECT_ID, "2201", "应付账款", 0);
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(stockSubject, disabled));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));
        assertTrue(exception.getMessage().contains("已停用"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsNonLeafSubject()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null),
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        FmGlSubject parent = subject(PAYABLE_SUBJECT_ID, "2201", "应付账款", 1);
        parent.setIsLeaf(0);
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(stockSubject, parent));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));
        assertTrue(exception.getMessage().contains("不是末级科目"));
    }

    @Test
    void resolveSourceKeyUsesSourceIdentity()
    {
        assertEquals(SOURCE_KEY, service.resolveSourceKey(command(new BigDecimal("100"))));
        ServiceException exception = assertThrows(ServiceException.class, () -> {
            VoucherGenerateCommand command = command(BigDecimal.ONE);
            command.setSourceNo("  ");
            service.resolveSourceKey(command);
        });
        assertTrue(exception.getMessage().contains("来源唯一键"));
    }

    @Test
    void generateCarriesRuleCashFlowItemOntoLine()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        FmGlVoucherRule debitRule = rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null);
        debitRule.setCashFlowItemId(300L);
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                debitRule,
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        when(cashFlowItemMapper.selectBatchIds(any())).thenReturn(List.of(cashFlowItem(300L, 1)));
        stubInserts();

        service.generate(command(new BigDecimal("100")));

        ArgumentCaptor<FmGlVoucherLine> lineCaptor = ArgumentCaptor.forClass(FmGlVoucherLine.class);
        verify(lineMapper, times(2)).insert(lineCaptor.capture());
        assertEquals(300L, lineCaptor.getAllValues().get(0).getCashFlowItemId());
        assertNull(lineCaptor.getAllValues().get(1).getCashFlowItemId());
    }

    @Test
    void generateRejectsCashFlowSubjectWithoutItemMapping()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null),
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        FmGlSubject cashSubject = subject(STOCK_SUBJECT_ID, "1001", "库存现金", 1);
        cashSubject.setCashFlowCheck(1);
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(cashSubject, payableSubject));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));
        assertTrue(exception.getMessage().contains("需要指定现金流量项目"));
        assertTrue(exception.getMessage().contains("库存现金"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
        verify(lineMapper, never()).insert(any(FmGlVoucherLine.class));
    }

    @Test
    void generateRejectsMissingCashFlowItem()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        FmGlVoucherRule debitRule = rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null);
        debitRule.setCashFlowItemId(300L);
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                debitRule,
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        when(cashFlowItemMapper.selectBatchIds(any())).thenReturn(List.of());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));
        assertTrue(exception.getMessage().contains("现金流量项目不存在"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    @Test
    void generateRejectsDisabledCashFlowItem()
    {
        when(templateMapper.selectList(any())).thenReturn(List.of(template));
        FmGlVoucherRule debitRule = rule(1, STOCK_SUBJECT_ID, FmsConstants.DIRECTION_DEBIT, "amount", null);
        debitRule.setCashFlowItemId(300L);
        when(ruleMapper.selectList(any())).thenReturn(List.of(
                debitRule,
                rule(2, PAYABLE_SUBJECT_ID, FmsConstants.DIRECTION_CREDIT, "amount", null)));
        when(cashFlowItemMapper.selectBatchIds(any())).thenReturn(List.of(cashFlowItem(300L, 0)));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.generate(command(new BigDecimal("100"))));
        assertTrue(exception.getMessage().contains("已停用"));
        verify(voucherMapper, never()).insert(any(FmGlVoucher.class));
    }

    private void stubInserts()
    {
        when(businessNumberService.generate(eq(FmsConstants.NUMBER_VOUCHER), anyMap()))
                .thenReturn("PV-202602-00001");
        doAnswer(invocation -> {
            FmGlVoucher voucher = invocation.getArgument(0);
            voucher.setId(VOUCHER_ID);
            return 1;
        }).when(voucherMapper).insert(any(FmGlVoucher.class));
        doAnswer(invocation -> {
            FmGlVoucherLine line = invocation.getArgument(0);
            line.setId(600L + line.getLineNo());
            return 1;
        }).when(lineMapper).insert(any(FmGlVoucherLine.class));
    }

    private FmCashFlowItem cashFlowItem(Long id, int enabled)
    {
        FmCashFlowItem item = new FmCashFlowItem();
        item.setId(id);
        item.setItemCode("CF01");
        item.setItemName("销售商品收到的现金");
        item.setEnabled(enabled);
        return item;
    }

    private VoucherGenerateCommand command(BigDecimal amount)
    {
        VoucherGenerateCommand command = new VoucherGenerateCommand();
        command.setSourceSystem("ERP");
        command.setSourceType("STOCK_IN");
        command.setSourceId(99L);
        command.setSourceNo("SI-2026-001");
        command.setVoucherDate(LocalDate.of(2026, 2, 10));
        command.setSummary("库存入库");
        command.setVariables(Map.of("amount", amount));
        return command;
    }

    private FmGlVoucherRule rule(int lineNo, Long subjectId, String direction, String expression,
            String summaryTemplate)
    {
        FmGlVoucherRule rule = new FmGlVoucherRule();
        rule.setId(800L + lineNo);
        rule.setTemplateId(template.getId());
        rule.setLineNo(lineNo);
        rule.setSubjectId(subjectId);
        rule.setDirection(direction);
        rule.setAmountExpression(expression);
        rule.setSummaryTemplate(summaryTemplate);
        return rule;
    }

    private FmGlSubject subject(Long id, String code, String name, int enabled)
    {
        FmGlSubject subject = new FmGlSubject();
        subject.setId(id);
        subject.setSubjectCode(code);
        subject.setSubjectName(name);
        subject.setEnabled(enabled);
        subject.setIsLeaf(1);
        return subject;
    }
}
