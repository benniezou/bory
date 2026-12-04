package com.bory.outsource.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 订单状态守卫与金额重算测试：固定 Task 4 已落地规则的对外行为。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceOrderRulesTest
{
    private static OsOrder order(String status)
    {
        OsOrder order = new OsOrder();
        order.setOrderStatus(status);
        return order;
    }

    private static OsOrderDetail detail(String planQty, String unitPrice, String taxRate)
    {
        OsOrderDetail line = new OsOrderDetail();
        line.setPlanQty(new BigDecimal(planQty));
        line.setUnitPrice(new BigDecimal(unitPrice));
        line.setTaxRate(taxRate == null ? null : new BigDecimal(taxRate));
        return line;
    }

    @Test
    @DisplayName("仅草稿允许编辑与审核")
    void draftOnly()
    {
        assertDoesNotThrow(() -> OutsourceOrderRules.assertDraft(order("DRAFT")));
        assertThrows(ServiceException.class, () -> OutsourceOrderRules.assertDraft(order("APPROVED")));
        assertThrows(ServiceException.class, () -> OutsourceOrderRules.assertApprovable(order("APPROVED")));
        assertDoesNotThrow(() -> OutsourceOrderRules.assertApprovable(order("DRAFT")));
    }

    @Test
    @DisplayName("取消守卫：状态 + 已确认单据双条件")
    void cancelGuard()
    {
        assertThrows(ServiceException.class, () -> OutsourceOrderRules.assertCancellable(order("APPROVED"), true));
        assertDoesNotThrow(() -> OutsourceOrderRules.assertCancellable(order("APPROVED"), false));
        assertDoesNotThrow(() -> OutsourceOrderRules.assertCancellable(order("DRAFT"), false));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> OutsourceOrderRules.assertCancellable(order("IN_PROGRESS"), false));
        assertTrue(ex.getMessage().contains("OS_ORDER_STATUS_NOT_CANCELLABLE"));
    }

    @Test
    @DisplayName("结案守卫：仅 APPROVED/IN_PROGRESS/COMPLETED")
    void closeGuard()
    {
        assertThrows(ServiceException.class, () -> OutsourceOrderRules.assertClosable(order("CANCELLED")));
        assertThrows(ServiceException.class, () -> OutsourceOrderRules.assertClosable(order("DRAFT")));
        assertDoesNotThrow(() -> OutsourceOrderRules.assertClosable(order("APPROVED")));
        assertDoesNotThrow(() -> OutsourceOrderRules.assertClosable(order("IN_PROGRESS")));
        assertDoesNotThrow(() -> OutsourceOrderRules.assertClosable(order("COMPLETED")));
    }

    @Test
    @DisplayName("金额重算：行金额 2 位、未税按 6 位中间量取 2 位、汇总为行合计")
    void recalcAmounts()
    {
        OsOrder order = order("DRAFT");
        OsOrderDetail line = detail("10", "12.5", "0.13");
        OutsourceOrderRules.recalc(order, List.of(line));
        assertEquals("125.00", line.getAmount().toPlainString());
        assertEquals("110.62", line.getUntaxedAmount().toPlainString());
        assertEquals("125.00", order.getTotalAmount().toPlainString());
        assertEquals("110.62", order.getUntaxedAmount().toPlainString());

        List<OsOrderDetail> lines = new ArrayList<>();
        OsOrderDetail second = detail("3", "7.29", "0");
        lines.add(line);
        lines.add(second);
        OutsourceOrderRules.recalc(order, lines);
        assertEquals("146.87", order.getTotalAmount().toPlainString());
        assertEquals("132.49", order.getUntaxedAmount().toPlainString());
    }

    @Test
    @DisplayName("空明细汇总归零；负税率拒绝；订单为空拒绝")
    void recalcGuards()
    {
        OsOrder empty = order("DRAFT");
        OutsourceOrderRules.recalc(empty, null);
        assertEquals("0.00", empty.getTotalAmount().toPlainString());
        assertEquals("0.00", empty.getUntaxedAmount().toPlainString());

        ServiceException tax = assertThrows(ServiceException.class,
                () -> OutsourceOrderRules.recalc(order("DRAFT"), List.of(detail("1", "1", "-0.01"))));
        assertTrue(tax.getMessage().contains("OS_ORDER_TAX_RATE_INVALID"));

        ServiceException nullOrder = assertThrows(ServiceException.class,
                () -> OutsourceOrderRules.assertDraft(null));
        assertTrue(nullOrder.getMessage().contains("OS_ORDER_NOT_FOUND"));
    }
}
