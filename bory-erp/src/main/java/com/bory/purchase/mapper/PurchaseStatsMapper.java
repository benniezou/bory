package com.bory.purchase.mapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购统计报表取数（BORY-12-0149 首批三指标，只读，不写库）。
 * <p>
 * 金额趋势两条聚合按归期日期列（order_date / receipt_date）走既有索引
 * （idx_order_date / idx_receipt_date）；交付及时率按 purchase_order_item.delivery_date
 * （idx_delivery_date）归期，收货日期经 purchase_receipt_item.po_item_id
 * （idx_po_item_id）派生表关联；价格序列走 supplier_price
 * （supplier_material_id, price_status, effective_date 复合索引）。
 * periodFormat 由服务层白名单生成（%Y-%m-%d / %Y-%m），不接受外部入参。
 *
 * @author bory
 * @date 2026-12-10
 */
@Mapper
public interface PurchaseStatsMapper
{
    /** 已生效订单按下单日归期的金额合计；NULL 金额单据单列计数，不计入合计 */
    List<Map<String, Object>> selectOrderAmountByPeriod(@Param("beginDate") LocalDate beginDate,
            @Param("endDate") LocalDate endDate, @Param("periodFormat") String periodFormat,
            @Param("supplierId") Long supplierId);

    /** 已入库收货单按收货日归期的本币金额合计；NULL 金额/NULL 汇率单据单列计数 */
    List<Map<String, Object>> selectReceiptAmountByPeriod(@Param("beginDate") LocalDate beginDate,
            @Param("endDate") LocalDate endDate, @Param("periodFormat") String periodFormat,
            @Param("supplierId") Long supplierId);

    /** 已生效订单行按要求交期归期的交付表现分桶计数（及时/迟交/超期部分/超期未收/未到期/已关闭/完成无收货日） */
    List<Map<String, Object>> selectDeliveryOnTimeByPeriod(@Param("beginDate") LocalDate beginDate,
            @Param("endDate") LocalDate endDate, @Param("periodFormat") String periodFormat,
            @Param("asOfDate") LocalDate asOfDate, @Param("supplierId") Long supplierId);

    /** 供应商 ACTIVE 价格时间序列（剔除有效期倒挂行），按序列键与生效日升序 */
    List<Map<String, Object>> selectPriceEvents(@Param("endDate") LocalDate endDate,
            @Param("supplierId") Long supplierId, @Param("materialCode") String materialCode);
}
