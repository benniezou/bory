package com.bory.fms.gl.support;

import java.util.ArrayList;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import org.springframework.stereotype.Component;

import com.bory.fms.support.AmountUtils;
/**
 * 期末结转状态判定：结转服务与结账预检/反结账门禁共用同一套口径，
 * 避免「已结转」在两处各判各的。
 */
@Component
public class CarryForwardSupport
{
    private final GlVoucherMapper voucherMapper;
    private final GlBalanceMapper balanceMapper;

    public CarryForwardSupport(GlVoucherMapper voucherMapper, GlBalanceMapper balanceMapper)
    {
        this.voucherMapper = voucherMapper;
        this.balanceMapper = balanceMapper;
    }

    /** 本期是否已有已过账的期末结转凭证（被红冲后原凭证转 REVERSED，视为未结转） */
    public boolean hasPostedCarryVoucher(Long periodId)
    {
        Long count = voucherMapper.selectCount(new LambdaQueryWrapper<GlVoucher>()
                .eq(GlVoucher::getPeriodId, periodId)
                .eq(GlVoucher::getSourceType, FinanceConstants.SOURCE_TYPE_CLOSE_CARRY)
                .eq(GlVoucher::getStatus, FinanceConstants.VOUCHER_POSTED));
        return count != null && count > 0;
    }

    /** 本期仍有期末余额的本位币损益类科目行（结转对象，也是结账预检的判据） */
    public List<GlBalance> pendingProfitBalances(Long periodId)
    {
        return profitBalances(periodId, true);
    }

    /** 本期仍有期末余额的外币损益类科目行；结转只处理本位币，存在即拒绝 */
    public List<GlBalance> foreignProfitBalances(Long periodId)
    {
        return profitBalances(periodId, false);
    }

    private List<GlBalance> profitBalances(Long periodId, boolean localCurrency)
    {
        List<GlBalance> rows = new ArrayList<>();
        for (GlBalance row : balanceMapper.selectViewByPeriod(periodId, null, null))
        {
            if (!FinanceConstants.CATEGORY_PROFIT.equals(row.getSubjectCategory()) || !hasEnding(row))
            {
                continue;
            }
            boolean isLocal = FinanceConstants.CURRENCY_CNY.equals(row.getCurrencyCode());
            if (isLocal == localCurrency)
            {
                rows.add(row);
            }
        }
        return rows;
    }

    private static boolean hasEnding(GlBalance row)
    {
        return AmountUtils.nvl(row.getEndingDebit()).signum() != 0
                || AmountUtils.nvl(row.getEndingCredit()).signum() != 0;
    }
}
