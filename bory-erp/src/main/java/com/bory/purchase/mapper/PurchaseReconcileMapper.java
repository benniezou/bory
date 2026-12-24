package com.bory.purchase.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购收货链路对账取数（BORY-12-0081，只读，不写库）。
 * <p>
 * 口径与 phase10 审计脚本 10.7_01/11 一致：收货侧仅统计未删除收货单
 * （purchase_receipt.del_flag='0'）；订单行累计与收货明细经
 * purchase_receipt_item.po_item_id（idx_po_item_id）关联。
 * 聚合走全量订单行（约 24 万行），加 MAX_EXECUTION_TIME 防护。
 *
 * @author bory
 * @date 2026-12-29
 */
@Mapper
public interface PurchaseReconcileMapper
{
    /** 链路总量：PO 行累计收货、有效收货明细到货/合格合计、未挂接 po_item 的收货明细 */
    Map<String, Object> selectReceiptChainTotals();

    /** 按迁移批次（create_by='CNERP' 为 LEGACY，其余 APP）聚合的行级差异分桶 */
    List<Map<String, Object>> selectCohortBuckets(@Param("tolerance") BigDecimal tolerance);

    /** 行级差异样本（按到货口径绝对差降序，limit 由服务层白名单夹取） */
    List<Map<String, Object>> selectMismatchSample(@Param("tolerance") BigDecimal tolerance,
            @Param("limit") int limit);

    /** 未挂接/悬空挂接 po_item 的收货明细样本（按到货量降序） */
    List<Map<String, Object>> selectUnlinkedReceiptItems(@Param("limit") int limit);
}
