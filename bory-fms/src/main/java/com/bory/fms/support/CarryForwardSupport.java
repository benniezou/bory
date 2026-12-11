package com.bory.fms.support;

import java.util.ArrayList;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmGlBalance;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.mapper.FmGlBalanceMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import org.springframework.stereotype.Component;

/**
 * 期末结转状态判定：结转服务与结账预检/反结账门禁共用同一套口径，
 * 避免「已结转」在两处各判各的。
 */
@Component
public class CarryForwardSupport
{
    private final FmGlVoucherMapper voucherMapper;
    private final FmGlBalanceMapper balanceMapper;

    public CarryForwardSupport(FmGlVoucherMapper voucherMapper, FmGlBalanceMapper balanceMapper)
    {
        this.voucherMapper = voucherMapper;
        this.balanceMapper = balanceMapper;
    }

    /** 本期是否已有已过账的期末结转凭证（被红冲后原凭证转 REVERSED，视为未结转） */
    public boolean hasPostedCarryVoucher(Long periodId)
    {
        Long count = voucherMapper.selectCount(new LambdaQueryWrapper<FmGlVoucher>()
                .eq(FmGlVoucher::getPeriodId, periodId)
                .eq(FmGlVoucher::getSourceType, FmsConstants.SOURCE_TYPE_CLOSE_CARRY)
                .eq(FmGlVoucher::getStatus, FmsConstants.VOUCHER_POSTED));
        return count != null && count > 0;
    }

    /** 本期仍有期末余额的本位币损益类科目行（结转对象，也是结账预检的判据） */
    public List<FmGlBalance> pendingProfitBalances(Long periodId)
    {
        return profitBalances(periodId, true);
    }

    /** 本期仍有期末余额的外币损益类科目行；结转只处理本位币，存在即拒绝 */
    public List<FmGlBalance> foreignProfitBalances(Long periodId)
    {
        return profitBalances(periodId, false);
    }

    private List<FmGlBalance> profitBalances(Long periodId, boolean localCurrency)
    {
        List<FmGlBalance> rows = new ArrayList<>();
        for (FmGlBalance row : balanceMapper.selectViewByPeriod(periodId, null, null))
        {
            if (!FmsConstants.CATEGORY_PROFIT.equals(row.getSubjectCategory()) || !hasEnding(row))
            {
                continue;
            }
            boolean isLocal = FmsConstants.CURRENCY_CNY.equals(row.getCurrencyCode());
            if (isLocal == localCurrency)
            {
                rows.add(row);
            }
        }
        return rows;
    }

    private static boolean hasEnding(FmGlBalance row)
    {
        return AmountUtils.nvl(row.getEndingDebit()).signum() != 0
                || AmountUtils.nvl(row.getEndingCredit()).signum() != 0;
    }
}
