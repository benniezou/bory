package com.bory.fms.ap.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.ApInvoiceLine;
import com.bory.fms.base.domain.AuxiliaryItem;
import com.bory.fms.base.domain.AuxiliaryType;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.dto.VoucherGenerateCommand;
import com.bory.fms.gl.domain.dto.VoucherSaveRequest;
import com.bory.fms.base.mapper.AuxiliaryItemMapper;
import com.bory.fms.base.mapper.AuxiliaryTypeMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.service.IVoucherGenerateService;
import com.bory.fms.gl.service.IVoucherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.MybatisPlusTestSupport;
/**
 * 应付凭证通道：发票按行科目分组装配（借行科目 + 借进项税 + 贷应付账款），
 * 付款走 AP_PAYMENT 模板；两条通道都必须 save/generate → review → post 顺序执行。
 */
class ApVoucherSupportTest
{
    @Mock
    private IVoucherGenerateService voucherGenerateService;
    @Mock
    private IVoucherService voucherService;
    @Mock
    private GlSubjectMapper subjectMapper;
    @Mock
    private AuxiliaryTypeMapper auxiliaryTypeMapper;
    @Mock
    private AuxiliaryItemMapper auxiliaryItemMapper;

    private ApVoucherSupport support;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        MybatisPlusTestSupport.initLambdaCache();
        support = new ApVoucherSupport(voucherGenerateService, voucherService, subjectMapper,
                auxiliaryTypeMapper, auxiliaryItemMapper);
    }

    @Test
    void postInvoiceVoucherAssemblesDebitsBySubjectAndTax()
    {
        when(subjectMapper.selectList(any()))
                .thenReturn(List.of(subject(900L, FinanceConstants.SUBJECT_CODE_INPUT_TAX)))
                .thenReturn(List.of(subject(901L, FinanceConstants.SUBJECT_CODE_AP_PAYABLE)));
        stubSupplierAuxCreated();
        when(voucherService.saveBusinessVoucher(any(VoucherSaveRequest.class))).thenReturn(77L);

        Long voucherId = support.postInvoiceVoucher(invoice(),
                List.of(line(101L, "100", "13", "113"), line(101L, "50", "6.5", "56.5"),
                        line(102L, "100", "13", "113")));

        assertEquals(77L, voucherId);
        InOrder order = inOrder(voucherService);
        ArgumentCaptor<VoucherSaveRequest> captor = ArgumentCaptor.forClass(VoucherSaveRequest.class);
        order.verify(voucherService).saveBusinessVoucher(captor.capture());
        order.verify(voucherService).review(77L);
        order.verify(voucherService).post(77L);

        VoucherSaveRequest request = captor.getValue();
        assertEquals(LocalDate.of(2026, 12, 5), request.getVoucherDate());
        assertEquals(FinanceConstants.VOUCHER_TYPE_GENERAL, request.getVoucherType());
        assertEquals(4, request.getLines().size());
        VoucherSaveRequest.VoucherLineRequest first = request.getLines().get(0);
        assertEquals(101L, first.getSubjectId());
        assertTrue(AmountUtils.equals(new BigDecimal("150"), first.getDebitAmount()));
        assertEquals(1, first.getLineNo());
        VoucherSaveRequest.VoucherLineRequest second = request.getLines().get(1);
        assertEquals(102L, second.getSubjectId());
        assertTrue(AmountUtils.equals(new BigDecimal("100"), second.getDebitAmount()));
        VoucherSaveRequest.VoucherLineRequest taxLine = request.getLines().get(2);
        assertEquals(900L, taxLine.getSubjectId());
        assertTrue(AmountUtils.equals(new BigDecimal("32.5"), taxLine.getDebitAmount()));
        assertEquals("进项税额", taxLine.getSummary());
        VoucherSaveRequest.VoucherLineRequest creditLine = request.getLines().get(3);
        assertEquals(901L, creditLine.getSubjectId());
        assertTrue(AmountUtils.equals(new BigDecimal("282.5"), creditLine.getCreditAmount()));
        assertNull(creditLine.getDebitAmount());
        assertEquals(1, creditLine.getAuxList().size());
        assertEquals(500L, creditLine.getAuxList().get(0).getAuxiliaryTypeId());
        assertEquals(600L, creditLine.getAuxList().get(0).getAuxiliaryItemId());

        assertEquals(FinanceConstants.SOURCE_SYSTEM, request.getSource().getSourceSystem());
        assertEquals(FinanceConstants.SOURCE_TYPE_AP_INVOICE, request.getSource().getSourceType());
        assertEquals(7L, request.getSource().getSourceId());
        assertEquals("AP-202612-00007", request.getSource().getSourceNo());
        // BORY-12-0338：sourceKey 由凭证服务按 来源系统:来源类型:来源单号 生成，调用方不再自报
        assertNull(request.getSource().getSourceKey());
        assertTrue(request.getSummary().contains("应付发票"));
    }

    @Test
    void postInvoiceVoucherReusesExistingSupplierAuxItem()
    {
        when(subjectMapper.selectList(any()))
                .thenReturn(List.of(subject(900L, FinanceConstants.SUBJECT_CODE_INPUT_TAX)))
                .thenReturn(List.of(subject(901L, FinanceConstants.SUBJECT_CODE_AP_PAYABLE)));
        when(auxiliaryTypeMapper.selectList(any()))
                .thenReturn(List.of(auxType(500L, 1)));
        when(auxiliaryItemMapper.selectList(any()))
                .thenReturn(List.of(auxItem(600L, 1)));
        when(voucherService.saveBusinessVoucher(any(VoucherSaveRequest.class))).thenReturn(77L);

        support.postInvoiceVoucher(invoice(), List.of(line(101L, "100", "13", "113")));

        ArgumentCaptor<VoucherSaveRequest> captor = ArgumentCaptor.forClass(VoucherSaveRequest.class);
        verify(voucherService).saveBusinessVoucher(captor.capture());
        VoucherSaveRequest.VoucherLineRequest creditLine =
                captor.getValue().getLines().get(captor.getValue().getLines().size() - 1);
        assertEquals(600L, creditLine.getAuxList().get(0).getAuxiliaryItemId());
        verify(auxiliaryItemMapper, never()).insert(any(AuxiliaryItem.class));
    }

    @Test
    void postInvoiceVoucherRejectsDisabledSupplierAuxItem()
    {
        when(subjectMapper.selectList(any()))
                .thenReturn(List.of(subject(900L, FinanceConstants.SUBJECT_CODE_INPUT_TAX)))
                .thenReturn(List.of(subject(901L, FinanceConstants.SUBJECT_CODE_AP_PAYABLE)));
        when(auxiliaryTypeMapper.selectList(any()))
                .thenReturn(List.of(auxType(500L, 1)));
        when(auxiliaryItemMapper.selectList(any()))
                .thenReturn(List.of(auxItem(600L, 0)));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.postInvoiceVoucher(invoice(), List.of(line(101L, "100", "13", "113"))));

        assertTrue(exception.getMessage().contains("辅助核算档案已停用"));
        verify(voucherService, never()).saveBusinessVoucher(any(VoucherSaveRequest.class));
    }

    @Test
    void postInvoiceVoucherSkipsTaxLineWhenZeroTax()
    {
        when(subjectMapper.selectList(any()))
                .thenReturn(List.of(subject(901L, FinanceConstants.SUBJECT_CODE_AP_PAYABLE)));
        stubSupplierAuxCreated();
        when(voucherService.saveBusinessVoucher(any(VoucherSaveRequest.class))).thenReturn(77L);

        support.postInvoiceVoucher(invoice(), List.of(line(101L, "100", "0", "100")));

        ArgumentCaptor<VoucherSaveRequest> captor = ArgumentCaptor.forClass(VoucherSaveRequest.class);
        verify(voucherService).saveBusinessVoucher(captor.capture());
        assertEquals(2, captor.getValue().getLines().size());
        assertTrue(AmountUtils.equals(new BigDecimal("100"),
                captor.getValue().getLines().get(0).getDebitAmount()));
        assertTrue(AmountUtils.equals(new BigDecimal("100"),
                captor.getValue().getLines().get(1).getCreditAmount()));
        verify(subjectMapper, times(1)).selectList(any());
    }

    @Test
    void postInvoiceVoucherRejectsMissingFixedSubject()
    {
        when(subjectMapper.selectList(any())).thenReturn(List.of());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.postInvoiceVoucher(invoice(), List.of(line(101L, "100", "13", "113"))));

        assertTrue(exception.getMessage().contains("无法生成应付凭证"));
    }

    @Test
    void postInvoiceVoucherRejectsEmptyLines()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.postInvoiceVoucher(invoice(), List.of()));

        assertTrue(exception.getMessage().contains("明细不存在"));
    }

    @Test
    void postInvoiceVoucherCreatesAuxFromSupplierNameWhenNoMasterLink()
    {
        when(subjectMapper.selectList(any()))
                .thenReturn(List.of(subject(900L, FinanceConstants.SUBJECT_CODE_INPUT_TAX)))
                .thenReturn(List.of(subject(901L, FinanceConstants.SUBJECT_CODE_AP_PAYABLE)));
        when(auxiliaryTypeMapper.selectList(any())).thenReturn(List.of(auxType(500L, 1)));
        when(auxiliaryItemMapper.selectList(any())).thenReturn(List.of());
        when(auxiliaryItemMapper.insert(any(AuxiliaryItem.class))).thenAnswer(invocation -> {
            AuxiliaryItem item = invocation.getArgument(0);
            item.setId(601L);
            return 1;
        });
        when(voucherService.saveBusinessVoucher(any(VoucherSaveRequest.class))).thenReturn(77L);

        ApInvoice invoice = invoice();
        invoice.setSupplierId(null);
        invoice.setSupplierCode(null);

        support.postInvoiceVoucher(invoice, List.of(line(101L, "100", "13", "113")));

        ArgumentCaptor<AuxiliaryItem> itemCaptor = ArgumentCaptor.forClass(AuxiliaryItem.class);
        verify(auxiliaryItemMapper).insert(itemCaptor.capture());
        assertEquals("SUP-供应商A", itemCaptor.getValue().getItemCode());
        assertEquals("SUPPLIER", itemCaptor.getValue().getSourceType());
        assertNull(itemCaptor.getValue().getSourceId());
        ArgumentCaptor<VoucherSaveRequest> captor = ArgumentCaptor.forClass(VoucherSaveRequest.class);
        verify(voucherService).saveBusinessVoucher(captor.capture());
        VoucherSaveRequest.VoucherLineRequest creditLine =
                captor.getValue().getLines().get(captor.getValue().getLines().size() - 1);
        assertEquals(601L, creditLine.getAuxList().get(0).getAuxiliaryItemId());
    }

    @Test
    void postPaymentVoucherGeneratesReviewsAndPostsInOrder()
    {
        when(voucherGenerateService.generate(any(VoucherGenerateCommand.class))).thenReturn(88L);

        Long voucherId = support.postPaymentVoucher(9L, "PY-202612-00009",
                LocalDate.of(2026, 12, 8), "供应商A", new BigDecimal("500"));

        assertEquals(88L, voucherId);
        InOrder order = inOrder(voucherGenerateService, voucherService);
        ArgumentCaptor<VoucherGenerateCommand> commandCaptor =
                ArgumentCaptor.forClass(VoucherGenerateCommand.class);
        order.verify(voucherGenerateService).generate(commandCaptor.capture());
        order.verify(voucherService).review(88L);
        order.verify(voucherService).post(88L);
        VoucherGenerateCommand command = commandCaptor.getValue();
        assertEquals(FinanceConstants.SOURCE_SYSTEM, command.getSourceSystem());
        assertEquals(FinanceConstants.SOURCE_TYPE_AP_PAYMENT, command.getSourceType());
        assertEquals(9L, command.getSourceId());
        assertEquals("PY-202612-00009", command.getSourceNo());
        assertEquals(LocalDate.of(2026, 12, 8), command.getVoucherDate());
        assertTrue(command.getSummary().contains("应付付款"));
        assertTrue(AmountUtils.equals(new BigDecimal("500"), command.getVariables().get("amount")));
    }

    @Test
    void reverseVoucherRequiresLinkedVoucher()
    {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> support.reverseVoucher(null, "红冲"));

        assertTrue(exception.getMessage().contains("未关联 GL 凭证"));
    }

    @Test
    void reverseVoucherDelegatesToVoucherService()
    {
        when(voucherService.reverse(88L, "原因")).thenReturn(99L);

        assertEquals(99L, support.reverseVoucher(88L, "原因"));
        verify(voucherService).reverse(88L, "原因");
    }

    private void stubSupplierAuxCreated()
    {
        when(auxiliaryTypeMapper.selectList(any())).thenReturn(List.of(auxType(500L, 1)));
        when(auxiliaryItemMapper.selectList(any())).thenReturn(List.of());
        when(auxiliaryItemMapper.insert(any(AuxiliaryItem.class))).thenAnswer(invocation -> {
            AuxiliaryItem item = invocation.getArgument(0);
            item.setId(600L);
            return 1;
        });
    }

    private AuxiliaryType auxType(Long id, Integer enabled)
    {
        AuxiliaryType type = new AuxiliaryType();
        type.setId(id);
        type.setTypeCode("SUPPLIER");
        type.setTypeName("供应商");
        type.setEnabled(enabled);
        type.setIsDeleted(0);
        return type;
    }

    private AuxiliaryItem auxItem(Long id, Integer enabled)
    {
        AuxiliaryItem item = new AuxiliaryItem();
        item.setId(id);
        item.setTypeId(500L);
        item.setItemCode("001");
        item.setItemName("供应商A");
        item.setSourceType("SUPPLIER");
        item.setSourceId(8L);
        item.setEnabled(enabled);
        item.setIsDeleted(0);
        return item;
    }

    private ApInvoice invoice()
    {
        ApInvoice invoice = new ApInvoice();
        invoice.setId(7L);
        invoice.setInvoiceNo("AP-202612-00007");
        invoice.setInvoiceDate(LocalDate.of(2026, 12, 5));
        invoice.setSupplierId(8L);
        invoice.setSupplierCode("001");
        invoice.setSupplierName("供应商A");
        return invoice;
    }

    private ApInvoiceLine line(Long subjectId, String excl, String tax, String incl)
    {
        ApInvoiceLine line = new ApInvoiceLine();
        line.setExpenseSubjectId(subjectId);
        line.setAmountExclTax(new BigDecimal(excl));
        line.setTaxAmount(new BigDecimal(tax));
        line.setAmountInclTax(new BigDecimal(incl));
        return line;
    }

    private GlSubject subject(Long id, String code)
    {
        GlSubject subject = new GlSubject();
        subject.setId(id);
        subject.setSubjectCode(code);
        subject.setSubjectName(code);
        subject.setEnabled(1);
        subject.setIsLeaf(1);
        subject.setIsDeleted(0);
        return subject;
    }
}
