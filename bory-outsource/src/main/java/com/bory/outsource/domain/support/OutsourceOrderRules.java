package com.bory.outsource.domain.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderDetail;

/**
 * 委外订单状态守卫与金额重算。
 * <p>状态机：DRAFT → APPROVED → IN_PROGRESS → COMPLETED → CLOSED，DRAFT/APPROVED 可取消。
 * 金额重算只做纯算术：行金额 2 位，未税金额按 6 位中间量再取 2 位，订单汇总为行合计。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public final class OutsourceOrderRules
{
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private OutsourceOrderRules() { }

    /**
     * 仅草稿允许编辑/提交。
     */
    public static void assertDraft(OsOrder order)
    {
        if (!STATUS_DRAFT.equals(statusOf(order)))
        {
            throw new ServiceException("OS_ORDER_STATUS_NOT_DRAFT: 仅草稿订单允许该操作");
        }
    }

    /**
     * 仅草稿允许审核。
     */
    public static void assertApprovable(OsOrder order)
    {
        if (!STATUS_DRAFT.equals(statusOf(order)))
        {
            throw new ServiceException("OS_ORDER_STATUS_NOT_APPROVABLE: 仅草稿订单允许审核");
        }
    }

    /**
     * 仅 APPROVED / IN_PROGRESS / COMPLETED 允许关闭。
     */
    public static void assertClosable(OsOrder order)
    {
        String status = statusOf(order);
        if (!STATUS_APPROVED.equals(status) && !STATUS_IN_PROGRESS.equals(status)
                && !STATUS_COMPLETED.equals(status))
        {
            throw new ServiceException("OS_ORDER_STATUS_NOT_CLOSABLE: 仅已审核/执行中/已完成的订单允许关闭");
        }
    }

    /**
     * 仅 DRAFT / APPROVED 且无已确认发料/收货单据时允许取消。
     */
    public static void assertCancellable(OsOrder order, boolean hasConfirmedDoc)
    {
        String status = statusOf(order);
        if (!STATUS_DRAFT.equals(status) && !STATUS_APPROVED.equals(status))
        {
            throw new ServiceException("OS_ORDER_STATUS_NOT_CANCELLABLE: 仅草稿或已审核订单允许取消");
        }
        if (hasConfirmedDoc)
        {
            throw new ServiceException("OS_ORDER_HAS_CONFIRMED_DOC: 已存在已确认的发料/收货单据，不能取消");
        }
    }

    /**
     * 重算行金额与订单汇总：行金额 = 计划量 × 单价（2 位），未税金额 = 行金额 / (1 + 税率)（2 位）。
     */
    public static void recalc(OsOrder order, List<OsOrderDetail> details)
    {
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalUntaxed = BigDecimal.ZERO;
        if (details != null)
        {
            for (OsOrderDetail line : details)
            {
                BigDecimal amount = nz(line.getPlanQty()).multiply(nz(line.getUnitPrice()))
                        .setScale(2, RoundingMode.HALF_UP);
                BigDecimal taxRate = nz(line.getTaxRate());
                if (taxRate.signum() < 0)
                {
                    throw new ServiceException("OS_ORDER_TAX_RATE_INVALID: 税率不能为负");
                }
                BigDecimal divisor = BigDecimal.ONE.add(taxRate);
                BigDecimal untaxed = amount.divide(divisor, 6, RoundingMode.HALF_UP)
                        .setScale(2, RoundingMode.HALF_UP);
                line.setAmount(amount);
                line.setUntaxedAmount(untaxed);
                totalAmount = totalAmount.add(amount);
                totalUntaxed = totalUntaxed.add(untaxed);
            }
        }
        order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        order.setUntaxedAmount(totalUntaxed.setScale(2, RoundingMode.HALF_UP));
    }

    private static String statusOf(OsOrder order)
    {
        if (order == null)
        {
            throw new ServiceException("OS_ORDER_NOT_FOUND: 订单不存在");
        }
        return order.getOrderStatus() == null ? "" : order.getOrderStatus();
    }

    private static BigDecimal nz(BigDecimal v)
    {
        return v == null ? BigDecimal.ZERO : v;
    }
}
