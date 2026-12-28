package com.bory.purchase.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 订货批量圆整规则（M-02）。
 * <p>
 * MOQ/MPQ 只落在供货资格表 {@code supplier_capability} 上，不在物料主数据：
 * 同一物料换个供应商，起订量与倍数就不同，圆整结果是"选商之后"才能确定的量。物料主数据里再建一套
 * moq/mpq 会形成双头口径（MRP 建议按物料、请购按供应商），因此本类只从供货资格（{@code supplier_capability}）取值。
 * </p>
 * <p>
 * 规则顺序不可颠倒：先抬到 MOQ 再按倍数上取整。反过来（先取整再抬底）会得到不是倍数整数倍的量，
 * 例如 demand=7、moq=10、multiple=5 应为 10 而不是 5 或 15。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
public final class LotSizePolicy
{
    /** 数量口径：与 {@code decimal(18,6)}/{@code decimal(20,6)} 列一致。 */
    private static final int QTY_SCALE = 6;

    private LotSizePolicy()
    {
    }

    /**
     * 按 MOQ 与采购倍数圆整需求量：先抬到 MOQ，再向上取整到倍数的整数倍。
     *
     * @param demand   净需求量，null 视为 0
     * @param moq      最小起订量，null 或非正表示不设底
     * @param multiple 采购倍数，null 或非正表示按 1 处理（不做倍数取整）
     */
    public static BigDecimal round(BigDecimal demand, BigDecimal moq, BigDecimal multiple)
    {
        BigDecimal qty = demand == null ? BigDecimal.ZERO : demand;
        if (moq != null && moq.signum() > 0 && qty.compareTo(moq) < 0)
        {
            qty = moq;
        }
        if (multiple != null && multiple.signum() > 0)
        {
            qty = qty.divide(multiple, 0, RoundingMode.CEILING).multiply(multiple);
        }
        return qty.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }
}
