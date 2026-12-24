package com.bory.purchase.service;

import java.time.LocalDate;
import com.bory.purchase.domain.dto.PurchaseAmountTrendReport;
import com.bory.purchase.domain.dto.PurchaseDeliveryOnTimeReport;
import com.bory.purchase.domain.dto.PurchasePriceChangeReport;

/**
 * 采购统计报表服务（BORY-12-0149 首批三指标：金额趋势、交付及时率、价格变化）。
 * 只读聚合，不建快照表、不写库。
 *
 * @author bory
 * @date 2026-12-10
 */
public interface IPurchaseStatsReportService
{
    /**
     * 金额趋势：已生效订单按下单日的价税合计 + 已入库收货单按收货日的本币金额，
     * 缺金额/缺汇率单据单列计数，不静默按 0 计。
     *
     * @param beginDate  起始日期（含），必填
     * @param endDate    结束日期（含），必填且不早于起始日期
     * @param granularity DAY / MONTH，缺省 MONTH
     * @param supplierId 供应商过滤（supplier.id，可空）
     */
    PurchaseAmountTrendReport amountTrend(LocalDate beginDate, LocalDate endDate,
            String granularity, Long supplierId);

    /**
     * 交付及时率：以已生效订单行要求交期归期，及时 = 已完成且最后收货日不晚于交期；
     * 超期部分到货与超期未到货计入分母；未到期、已关闭、完成但无可关联收货日单列。
     *
     * @param beginDate  要求交期窗口起始（含），必填
     * @param endDate    要求交期窗口结束（含），必填
     * @param granularity DAY / MONTH，缺省 MONTH
     * @param supplierId 供应商过滤（可空）
     */
    PurchaseDeliveryOnTimeReport deliveryOnTime(LocalDate beginDate, LocalDate endDate,
            String granularity, Long supplierId);

    /**
     * 价格变化：供应商 ACTIVE 价格序列按月环比，只输出窗口内发生调价的期间。
     *
     * @param beginDate    窗口起始（含），必填
     * @param endDate      窗口结束（含），必填
     * @param supplierId   供应商过滤（可空）
     * @param materialCode 物料编码模糊过滤（可空）
     */
    PurchasePriceChangeReport priceChange(LocalDate beginDate, LocalDate endDate,
            Long supplierId, String materialCode);
}
