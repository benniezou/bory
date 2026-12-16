package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.Item;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface ItemMapper extends BaseMapper<Item> {

    @Select("SELECT COUNT(1) FROM gad_item WHERE company_id = #{companyId} AND item_code = #{itemCode} AND del_flag = '0'")
    long countSameCode(@Param("companyId") Long companyId, @Param("itemCode") String itemCode);

    @Select("SELECT COUNT(1) FROM gad_item WHERE company_id = #{companyId} AND category_id = #{categoryId} AND del_flag = '0'")
    long countByCategory(@Param("companyId") Long companyId, @Param("categoryId") Long categoryId);

    /** 判重三元组（02.1.1 §5.1）：归一化名称 + 叶子分类 + 归一化规格，单位不参与。 */
    @Select("SELECT * FROM gad_item WHERE company_id = #{companyId} AND category_id = #{categoryId}"
            + " AND name_normalized = #{nameNormalized} AND spec_normalized = #{specNormalized}"
            + " AND del_flag = '0' AND id <> #{excludeId} ORDER BY id LIMIT 5")
    List<Item> selectDuplicates(@Param("companyId") Long companyId, @Param("categoryId") Long categoryId,
                                @Param("nameNormalized") String nameNormalized,
                                @Param("specNormalized") String specNormalized,
                                @Param("excludeId") Long excludeId);

    /** 疑似重复（§5.3）：名称归一一致、规格不同，仅提示不阻断。 */
    @Select("SELECT * FROM gad_item WHERE company_id = #{companyId} AND name_normalized = #{nameNormalized}"
            + " AND del_flag = '0' AND id <> #{excludeId} ORDER BY id LIMIT 5")
    List<Item> selectSameName(@Param("companyId") Long companyId,
                              @Param("nameNormalized") String nameNormalized,
                              @Param("excludeId") Long excludeId);

    /** 库存流水是否存在（§10.3 / IT-E10：有流水不得改为非库存物品） */
    @Select("SELECT COUNT(1) FROM gad_stock_transaction WHERE company_id = #{companyId} AND item_id = #{itemId}")
    long countStockFlow(@Param("companyId") Long companyId, @Param("itemId") Long itemId);

    /** 现存数量合计（§10.1 / IT-E09：有库存余额只能暂停不能关闭） */
    @Select("SELECT IFNULL(SUM(on_hand_qty), 0) FROM gad_stock_balance"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}")
    BigDecimal sumOnHandQty(@Param("companyId") Long companyId, @Param("itemId") Long itemId);

    /** 未完结采购引用数（§10.1：有在途单据不得关闭，列示后再操作） */
    @Select("SELECT COUNT(1) FROM ("
            + " SELECT 1 FROM gad_purchase_request_line l JOIN gad_purchase_request r ON r.id = l.request_id"
            + "  WHERE l.item_id = #{itemId} AND r.company_id = #{companyId} AND r.del_flag = '0'"
            + "    AND r.status NOT IN ('CLOSED','CANCELLED')"
            + " UNION ALL"
            + " SELECT 1 FROM gad_purchase_execution_item ei JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + "  WHERE ei.item_id = #{itemId} AND e.company_id = #{companyId} AND e.del_flag = '0'"
            + "    AND e.status NOT IN ('CLOSED','CANCELLED','REVERSED')"
            + " UNION ALL"
            + " SELECT 1 FROM gad_receipt_line rl JOIN gad_receipt rc ON rc.id = rl.receipt_id"
            + "  WHERE rl.item_id = #{itemId} AND rc.company_id = #{companyId} AND rc.del_flag = '0'"
            + "    AND rc.status NOT IN ('CLOSED','CANCELLED')"
            + ") t")
    long countOpenPurchaseRefs(@Param("companyId") Long companyId, @Param("itemId") Long itemId);

    /**
     * 确认时命中同物（02.1.1 §10.4 / IT-E08）：草稿请购明细改指存留物品，历史单据不动。
     *
     * @return 改指的明细行数
     */
    @Update("UPDATE gad_purchase_request_line l JOIN gad_purchase_request r ON r.id = l.request_id"
            + " SET l.item_id = #{winnerId}, l.item_code_snapshot = #{winnerCode},"
            + "     l.item_name_snapshot = #{winnerName}, l.specification_snapshot = #{winnerSpec},"
            + "     l.unit_code = #{winnerUnit}, l.updated_at = NOW(3)"
            + " WHERE r.company_id = #{companyId} AND r.del_flag = '0' AND r.status = 'DRAFT'"
            + "   AND l.item_id = #{loserId}")
    int repointDraftRequestLines(@Param("companyId") Long companyId, @Param("loserId") Long loserId,
                                 @Param("winnerId") Long winnerId, @Param("winnerCode") String winnerCode,
                                 @Param("winnerName") String winnerName, @Param("winnerSpec") String winnerSpec,
                                 @Param("winnerUnit") String winnerUnit);
}
