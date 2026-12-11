package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApInvoiceLine;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.dto.ApInvoiceSaveRequest;
import com.bory.fms.mapper.FmApInvoiceLineMapper;
import com.bory.fms.mapper.FmApInvoiceMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.service.IFmApWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.ApVoucherSupport;
import com.bory.fms.support.MybatisPlusTestSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 应付发票：行科目校验、行汇总派生、状态机 CAS、过账装配凭证、零核销才可红冲 */
class FmApInvoiceServiceImplTest
{
    @Mock
    private FmApInvoiceMapper invoiceMapper;
    @Mock
    private FmApInvoiceLineMapper lineMapper;
    @Mock
    private FmGlSubjectMapper subjectMapper;
    @Mock
    private IFmApWriteoffService writeoffService;
    @Mock
    private ApVoucherSupport apVoucherSupport;
    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private FmApInvoiceServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
    }

    @Test
    void saveComputesHeaderFromLines()
    {
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(
                subject(101L, "6601", "办公费用"), subject(102L, "6602", "差旅费用")));
        when(businessNumberService.generate(eq(FmsConstants.NUMBER_AP_INVOICE), anyMap()))
                .thenReturn("AP-202612-00001");
        when(invoiceMapper.insert(any(FmApInvoice.class))).thenAnswer(invocation -> {
            invocation.<FmApInvoice>getArgument(0).setId(100L);
            return 1;
        });

        ApInvoiceSaveRequest request = request();
        ApInvoiceSaveRequest.Line manual = new ApInvoiceSaveRequest.Line();
        manual.setExpenseSubjectId(102L);
        manual.setItemName("服务B");
        manual.setQty(new BigDecimal("1"));
        manual.setPriceExclTax(new BigDecimal("50"));
        manual.setTaxRate(new BigDecimal("0.13"));
        manual.setTaxAmount(new BigDecimal("6.51"));
        request.setLines(List.of(request.getLines().get(0), manual));

        Long id = service.save(request);

        assertEquals(100L, id);
        ArgumentCaptor<FmApInvoice> invoiceCaptor = ArgumentCaptor.forClass(FmApInvoice.class);
        verify(invoiceMapper).insert(invoiceCaptor.capture());
        FmApInvoice saved = invoiceCaptor.getValue();
        assertEquals(FmsConstants.VOUCHER_DRAFT, saved.getStatus());
        assertEquals(FmsConstants.CURRENCY_CNY, saved.getCurrencyCode());
        assertEquals(0, saved.getExchangeRate().compareTo(BigDecimal.ONE));
        assertTrue(AmountUtils.equals(new BigDecimal("250"), saved.getAmountExclTax()));
        assertTrue(AmountUtils.equals(new BigDecimal("32.51"), saved.getTaxAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("282.51"), saved.getAmountInclTax()));
        assertTrue(AmountUtils.equals(new BigDecimal("282.51"), saved.getOutstandingAmount()));
        assertTrue(AmountUtils.isZero(saved.getPaidAmount()));

        ArgumentCaptor<FmApInvoiceLine> lineCaptor = ArgumentCaptor.forClass(FmApInvoiceLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(lineCaptor.capture());
        List<FmApInvoiceLine> lines = lineCaptor.getAllValues();
        assertEquals(1, lines.get(0).getLineNo());
        assertEquals(101L, lines.get(0).getExpenseSubjectId());
        assertTrue(AmountUtils.equals(new BigDecimal("200"), lines.get(0).getAmountExclTax()));
        assertTrue(AmountUtils.equals(new BigDecimal("26"), lines.get(0).getTaxAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("226"), lines.get(0).getAmountInclTax()));
        assertEquals(2, lines.get(1).getLineNo());
        assertEquals(102L, lines.get(1).getExpenseSubjectId());
        assertTrue(AmountUtils.equals(new BigDecimal("6.51"), lines.get(1).getTaxAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("56.51"), lines.get(1).getAmountInclTax()));
    }

    @Test
    void saveRejectsMissingExpenseSubject()
    {
        ApInvoiceSaveRequest request = request();
        request.getLines().get(0).setExpenseSubjectId(null);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("借方科目不能为空"));
        verify(invoiceMapper, never()).insert(any(FmApInvoice.class));
    }

    @Test
    void saveRejectsForbiddenExpenseSubject()
    {
        when(subjectMapper.selectBatchIds(any()))
                .thenReturn(List.of(subject(201L, "2202", "应付账款")));
        ApInvoiceSaveRequest request = request();
        request.getLines().get(0).setExpenseSubjectId(201L);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("不能选择"));
        verify(invoiceMapper, never()).insert(any(FmApInvoice.class));
    }

    @Test
    void saveRejectsDisabledOrNonLeafSubject()
    {
        FmGlSubject disabled = subject(101L, "6601", "办公费用");
        disabled.setEnabled(0);
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(disabled));
        ApInvoiceSaveRequest disabledRequest = request();
        ServiceException disabledException = assertThrows(ServiceException.class,
                () -> service.save(disabledRequest));
        assertTrue(disabledException.getMessage().contains("已停用"));

        FmGlSubject parent = subject(101L, "6601", "办公费用");
        parent.setIsLeaf(0);
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(parent));
        ApInvoiceSaveRequest parentRequest = request();
        ServiceException parentException = assertThrows(ServiceException.class,
                () -> service.save(parentRequest));
        assertTrue(parentException.getMessage().contains("不是末级科目"));
    }

    @Test
    void saveRejectsNonCny()
    {
        ApInvoiceSaveRequest request = request();
        request.setCurrencyCode("USD");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("本位币"));
        verify(invoiceMapper, never()).insert(any(FmApInvoice.class));
    }

    @Test
    void saveRejectsZeroTotal()
    {
        when(subjectMapper.selectBatchIds(any())).thenReturn(List.of(subject(101L, "6601", "办公费用")));
        ApInvoiceSaveRequest request = request();
        request.getLines().get(0).setPriceExclTax(BigDecimal.ZERO);
        request.getLines().get(0).setTaxRate(BigDecimal.ZERO);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.save(request));

        assertTrue(exception.getMessage().contains("不能为零"));
    }

    @Test
    void reviewReportsConcurrentChange()
    {
        when(invoiceMapper.selectById(5L)).thenReturn(draftInvoice());
        when(invoiceMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.review(5L));

        assertTrue(exception.getMessage().contains("已被他人变更"));
    }

    @Test
    void postAssemblesVoucherThroughSupport()
    {
        FmApInvoice invoice = reviewedInvoice();
        List<FmApInvoiceLine> lines = List.of(line(1, 101L, "200", "26", "226"));
        when(invoiceMapper.selectForUpdate(6L)).thenReturn(invoice);
        when(lineMapper.selectList(any())).thenReturn(lines);
        when(apVoucherSupport.postInvoiceVoucher(invoice, lines)).thenReturn(900L);
        when(invoiceMapper.update(any(), any())).thenReturn(1);

        service.post(6L);

        ArgumentCaptor<List<FmApInvoiceLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(apVoucherSupport).postInvoiceVoucher(eq(invoice), linesCaptor.capture());
        assertEquals(1, linesCaptor.getValue().size());
        verify(invoiceMapper).update(any(), any());
    }

    @Test
    void postReportsConcurrentChange()
    {
        FmApInvoice invoice = reviewedInvoice();
        when(invoiceMapper.selectForUpdate(6L)).thenReturn(invoice);
        when(lineMapper.selectList(any())).thenReturn(List.of(line(1, 101L, "200", "26", "226")));
        when(apVoucherSupport.postInvoiceVoucher(any(), any())).thenReturn(900L);
        when(invoiceMapper.update(any(), any())).thenReturn(0);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.post(6L));

        assertTrue(exception.getMessage().contains("已被他人变更"));
    }

    @Test
    void postRejectsUnreviewedInvoice()
    {
        FmApInvoice invoice = reviewedInvoice();
        invoice.setStatus(FmsConstants.VOUCHER_POSTED);
        when(invoiceMapper.selectForUpdate(6L)).thenReturn(invoice);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.post(6L));

        assertTrue(exception.getMessage().contains("只有已审核发票可以过账"));
        verify(apVoucherSupport, never()).postInvoiceVoucher(any(), any());
    }

    @Test
    void reverseRejectsWhenWriteoffExists()
    {
        FmApInvoice invoice = reviewedInvoice();
        invoice.setStatus(FmsConstants.VOUCHER_POSTED);
        invoice.setVoucherId(555L);
        invoice.setPaidAmount(new BigDecimal("10.000000"));
        when(invoiceMapper.selectForUpdate(7L)).thenReturn(invoice);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.reverse(7L, "红冲"));

        assertTrue(exception.getMessage().contains("反核销"));
        verify(apVoucherSupport, never()).reverseVoucher(any(), any());
    }

    @Test
    void reverseDelegatesVoucherReversal()
    {
        FmApInvoice invoice = reviewedInvoice();
        invoice.setId(7L);
        invoice.setStatus(FmsConstants.VOUCHER_POSTED);
        invoice.setVoucherId(555L);
        when(invoiceMapper.selectForUpdate(7L)).thenReturn(invoice);
        when(apVoucherSupport.reverseVoucher(555L, "录错供应商")).thenReturn(901L);
        when(invoiceMapper.update(any(), any())).thenReturn(1);

        Long reversalId = service.reverse(7L, "录错供应商");

        assertEquals(901L, reversalId);
        verify(apVoucherSupport).reverseVoucher(555L, "录错供应商");
    }

    @Test
    void deleteRejectsNonDraft()
    {
        FmApInvoice invoice = draftInvoice();
        invoice.setStatus(FmsConstants.VOUCHER_REVIEWED);
        when(invoiceMapper.selectById(8L)).thenReturn(invoice);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.delete(8L));

        assertTrue(exception.getMessage().contains("只有草稿发票可以删除"));
        verify(lineMapper, never()).delete(any());
    }

    private ApInvoiceSaveRequest request()
    {
        ApInvoiceSaveRequest request = new ApInvoiceSaveRequest();
        request.setInvoiceDate(LocalDate.of(2026, 12, 5));
        request.setSupplierName("供应商A");
        ApInvoiceSaveRequest.Line line = new ApInvoiceSaveRequest.Line();
        line.setExpenseSubjectId(101L);
        line.setItemName("商品A");
        line.setQty(new BigDecimal("2"));
        line.setPriceExclTax(new BigDecimal("100"));
        line.setTaxRate(new BigDecimal("0.13"));
        request.setLines(new java.util.ArrayList<>(List.of(line)));
        return request;
    }

    private FmGlSubject subject(Long id, String code, String name)
    {
        FmGlSubject subject = new FmGlSubject();
        subject.setId(id);
        subject.setSubjectCode(code);
        subject.setSubjectName(name);
        subject.setEnabled(1);
        subject.setIsLeaf(1);
        subject.setIsDeleted(0);
        return subject;
    }

    private FmApInvoiceLine line(int lineNo, Long subjectId, String excl, String tax, String incl)
    {
        FmApInvoiceLine line = new FmApInvoiceLine();
        line.setLineNo(lineNo);
        line.setExpenseSubjectId(subjectId);
        line.setAmountExclTax(new BigDecimal(excl));
        line.setTaxAmount(new BigDecimal(tax));
        line.setAmountInclTax(new BigDecimal(incl));
        return line;
    }

    private FmApInvoice draftInvoice()
    {
        FmApInvoice invoice = new FmApInvoice();
        invoice.setId(5L);
        invoice.setInvoiceNo("AP-202612-00005");
        invoice.setInvoiceDate(LocalDate.of(2026, 12, 5));
        invoice.setSupplierName("供应商A");
        invoice.setStatus(FmsConstants.VOUCHER_DRAFT);
        invoice.setIsDeleted(0);
        return invoice;
    }

    private FmApInvoice reviewedInvoice()
    {
        FmApInvoice invoice = draftInvoice();
        invoice.setId(6L);
        invoice.setInvoiceNo("AP-202612-00006");
        invoice.setStatus(FmsConstants.VOUCHER_REVIEWED);
        invoice.setAmountExclTax(new BigDecimal("200.000000"));
        invoice.setTaxAmount(new BigDecimal("26.000000"));
        invoice.setAmountInclTax(new BigDecimal("226.000000"));
        invoice.setPaidAmount(BigDecimal.ZERO);
        invoice.setOutstandingAmount(new BigDecimal("226.000000"));
        return invoice;
    }
}
