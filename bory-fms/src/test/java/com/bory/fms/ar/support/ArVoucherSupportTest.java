package com.bory.fms.ar.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.dto.VoucherGenerateCommand;
import com.bory.fms.gl.service.IVoucherGenerateService;
import com.bory.fms.gl.service.IVoucherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 业务单据凭证通道：生成 → 审核 → 过账顺序不可乱，来源键字段齐全 */
class ArVoucherSupportTest
{
    @Mock
    private IVoucherGenerateService voucherGenerateService;
    @Mock
    private IVoucherService voucherService;

    private ArVoucherSupport support;

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        support = new ArVoucherSupport(voucherGenerateService, voucherService);
    }

    @Test
    void postBusinessVoucherGeneratesReviewsAndPostsInOrder()
    {
        when(voucherGenerateService.generate(any(VoucherGenerateCommand.class))).thenReturn(77L);

        Long voucherId = support.postBusinessVoucher(FinanceConstants.SOURCE_TYPE_AR_INVOICE, 1L,
                "AR-202612-00001", LocalDate.of(2026, 12, 5), "应收发票 AR-202612-00001 客户A",
                Map.of("inclTax", new BigDecimal("226")), new BigDecimal("226.00"));

        assertEquals(77L, voucherId);
        InOrder order = inOrder(voucherGenerateService, voucherService);
        ArgumentCaptor<VoucherGenerateCommand> commandCaptor =
                ArgumentCaptor.forClass(VoucherGenerateCommand.class);
        order.verify(voucherGenerateService).generate(commandCaptor.capture());
        order.verify(voucherService).review(77L);
        order.verify(voucherService).post(77L);
        VoucherGenerateCommand command = commandCaptor.getValue();
        assertEquals(FinanceConstants.SOURCE_SYSTEM, command.getSourceSystem());
        assertEquals(FinanceConstants.SOURCE_TYPE_AR_INVOICE, command.getSourceType());
        assertEquals(1L, command.getSourceId());
        assertEquals("AR-202612-00001", command.getSourceNo());
        assertEquals(LocalDate.of(2026, 12, 5), command.getVoucherDate());
        assertTrue(command.getSummary().contains("应收发票"));
        assertEquals(0, command.getVariables().get("inclTax").compareTo(new BigDecimal("226")));
        assertEquals(0, command.getExpectedAmount().compareTo(new BigDecimal("226")));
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
}
