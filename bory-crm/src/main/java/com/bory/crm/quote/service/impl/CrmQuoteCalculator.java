package com.bory.crm.quote.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import com.bory.common.exception.ServiceException;
import com.bory.crm.common.support.CrmCodeValidator;
import com.bory.crm.quote.CrmQuoteConstants;
import com.bory.crm.quote.dto.CrmQuoteDtos;

/**
 * 销售报价金额计算器：后端统一按 scale=6、RoundingMode.HALF_UP 计算，不信任前端传入金额。
 */
final class CrmQuoteCalculator
{
    private static final int SCALE = 6;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, ROUNDING);
    private static final BigDecimal ONE = BigDecimal.ONE.setScale(SCALE, ROUNDING);

    private CrmQuoteCalculator()
    {
    }

    static CalculationResult calculate(int taxIncluded, List<CrmQuoteDtos.ItemInput> items)
    {
        if (taxIncluded != CrmQuoteConstants.FLAG_NO && taxIncluded != CrmQuoteConstants.FLAG_YES)
        {
            throw new ServiceException("含税标识仅支持0或1");
        }
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("报价明细不能为空");
        }
        List<CalculatedLine> lines = new ArrayList<>();
        BigDecimal subtotal = ZERO;
        BigDecimal discount = ZERO;
        BigDecimal untaxed = ZERO;
        BigDecimal tax = ZERO;
        BigDecimal total = ZERO;
        int index = 0;
        for (CrmQuoteDtos.ItemInput input : items)
        {
            index++;
            if (input == null)
            {
                throw new ServiceException("报价明细不能为空");
            }
            if (input.lineNo() != null && input.lineNo().intValue() != index)
            {
                throw new ServiceException("明细行号必须从1开始连续");
            }
            int lineNo = index;
            int sortOrder = lineNo;
            if (input.sortOrder() != null)
            {
                if (input.sortOrder() < 0)
                {
                    throw new ServiceException("明细排序号不能为负数");
                }
                sortOrder = input.sortOrder();
            }
            String productCode = CrmCodeValidator.requireText(input.productCode(), "产品编码");
            String productName = CrmCodeValidator.requireText(input.productName(), "产品名称");
            String unitCode = CrmCodeValidator.requireText(input.unitCode(), "计量单位");
            if (productCode.length() > 64)
            {
                throw new ServiceException("产品编码不能超过64个字符");
            }
            if (productName.length() > 200)
            {
                throw new ServiceException("产品名称不能超过200个字符");
            }
            if (unitCode.length() > 32)
            {
                throw new ServiceException("计量单位不能超过32个字符");
            }
            String specification = CrmCodeValidator.trimToNull(input.specification());
            if (specification != null && specification.length() > 500)
            {
                throw new ServiceException("产品规格不能超过500个字符");
            }
            String remarks = CrmCodeValidator.trimToNull(input.remarks());
            if (remarks != null && remarks.length() > 500)
            {
                throw new ServiceException("明细备注不能超过500个字符");
            }
            if (input.quantity() == null)
            {
                throw new ServiceException("报价数量不能为空");
            }
            if (input.quantity().compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("报价数量必须大于0");
            }
            BigDecimal quantity = input.quantity().setScale(SCALE, ROUNDING);
            if (quantity.compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("报价数量必须大于0");
            }
            if (input.unitPrice() == null)
            {
                throw new ServiceException("报价单价不能为空");
            }
            if (input.unitPrice().compareTo(BigDecimal.ZERO) < 0)
            {
                throw new ServiceException("报价单价不能为负数");
            }
            BigDecimal unitPrice = input.unitPrice().setScale(SCALE, ROUNDING);
            BigDecimal discountRate = input.discountRate() == null ? ONE : input.discountRate();
            if (discountRate.compareTo(BigDecimal.ZERO) < 0 || discountRate.compareTo(BigDecimal.ONE) > 0)
            {
                throw new ServiceException("折扣系数必须在0到1之间");
            }
            discountRate = discountRate.setScale(SCALE, ROUNDING);
            BigDecimal taxRate = input.taxRate() == null ? ZERO : input.taxRate();
            if (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(BigDecimal.ONE) > 0)
            {
                throw new ServiceException("税率必须在0到1之间");
            }
            taxRate = taxRate.setScale(SCALE, ROUNDING);

            BigDecimal gross = scale(quantity.multiply(unitPrice));
            BigDecimal discounted = scale(gross.multiply(discountRate));
            BigDecimal lineDiscount = scale(gross.subtract(discounted));
            BigDecimal lineUntaxed;
            BigDecimal lineTax;
            BigDecimal lineTotal;
            if (taxIncluded == CrmQuoteConstants.FLAG_YES)
            {
                // 含税单价口径：折后含税金额先得出，再拆分不含税金额与税额
                lineTotal = discounted;
                if (taxRate.compareTo(BigDecimal.ZERO) == 0)
                {
                    lineUntaxed = lineTotal;
                    lineTax = ZERO;
                }
                else
                {
                    lineUntaxed = lineTotal.divide(BigDecimal.ONE.add(taxRate), SCALE, ROUNDING);
                    lineTax = scale(lineTotal.subtract(lineUntaxed));
                }
            }
            else
            {
                // 未税单价口径：折后未税金额得出后，再加税计算含税金额
                lineUntaxed = discounted;
                lineTax = scale(lineUntaxed.multiply(taxRate));
                lineTotal = scale(lineUntaxed.add(lineTax));
            }
            lines.add(new CalculatedLine(lineNo, sortOrder, input.productId(), productCode, productName,
                    specification, unitCode, quantity, unitPrice, discountRate, lineDiscount, taxRate,
                    lineUntaxed, lineTax, lineTotal, remarks));
            subtotal = scale(subtotal.add(gross));
            discount = scale(discount.add(lineDiscount));
            untaxed = scale(untaxed.add(lineUntaxed));
            tax = scale(tax.add(lineTax));
            total = scale(total.add(lineTotal));
        }
        return new CalculationResult(lines, subtotal, discount, untaxed, tax, total);
    }

    private static BigDecimal scale(BigDecimal value)
    {
        if (value == null)
        {
            return ZERO;
        }
        return value.setScale(SCALE, ROUNDING);
    }

    record CalculationResult(
            List<CalculatedLine> lines,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            BigDecimal untaxedAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount)
    {
    }

    record CalculatedLine(
            int lineNo,
            int sortOrder,
            Long productId,
            String productCode,
            String productName,
            String specification,
            String unitCode,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountRate,
            BigDecimal discountAmount,
            BigDecimal taxRate,
            BigDecimal untaxedAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            String remarks)
    {
    }
}
