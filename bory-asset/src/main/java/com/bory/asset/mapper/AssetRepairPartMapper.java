package com.bory.asset.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.asset.domain.AssetRepairPart;
import com.bory.asset.domain.vo.AssetRepairPartVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 维修备件行 Mapper
 *
 * @author bory
 * @date 2026-12-04
 */
@Mapper
public interface AssetRepairPartMapper extends BaseMapper<AssetRepairPart>
{
    /**
     * 工单备件行 + 领料单 + 出库明细快照。
     * <p>join 用 {@code ii.source_line_id = rp.id}：出库明细行号会被库存服务重排，靠行号 join 会错位。</p>
     */
    @Select("SELECT rp.id, rp.repair_id, rp.asset_id, rp.line_no, rp.material_id, rp.material_code, "
            + "rp.material_name, rp.spec_model, rp.unit_id, rp.unit_name, rp.plan_qty, rp.issue_id, "
            + "i.issue_no, i.doc_status AS issue_status, "
            // 草稿阶段的数量与单价都不是成本快照，只展示已过账口径（design §4.10）
            + "CASE WHEN i.doc_status = 'POSTED' THEN ii.issue_qty END AS issued_qty, "
            + "CASE WHEN i.doc_status = 'POSTED' THEN ii.unit_cost END AS unit_cost, ii.lot_no "
            + "FROM asset_repair_part rp "
            + "LEFT JOIN inv_issue i ON i.id = rp.issue_id AND i.del_flag = '0' "
            + "LEFT JOIN inv_issue_item ii ON ii.issue_id = rp.issue_id AND ii.source_line_id = rp.id AND ii.del_flag = '0' "
            + "WHERE rp.repair_id = #{repairId} ORDER BY rp.line_no")
    List<AssetRepairPartVO> selectPartVOs(@Param("repairId") Long repairId);

    /** 工单累计备件成本：只算已过账出库单（design §4.10） */
    @Select("SELECT COALESCE(SUM(ii.issue_qty * ii.unit_cost), 0) FROM asset_repair_part rp "
            + "JOIN inv_issue i ON i.id = rp.issue_id AND i.doc_status = 'POSTED' AND i.del_flag = '0' "
            + "JOIN inv_issue_item ii ON ii.issue_id = i.id AND ii.source_line_id = rp.id AND ii.del_flag = '0' "
            + "WHERE rp.repair_id = #{repairId}")
    BigDecimal sumPostedCostByRepair(@Param("repairId") Long repairId);

    /** 单台设备累计备件成本：只算已过账出库单 */
    @Select("SELECT COALESCE(SUM(ii.issue_qty * ii.unit_cost), 0) FROM asset_repair_part rp "
            + "JOIN inv_issue i ON i.id = rp.issue_id AND i.doc_status = 'POSTED' AND i.del_flag = '0' "
            + "JOIN inv_issue_item ii ON ii.issue_id = i.id AND ii.source_line_id = rp.id AND ii.del_flag = '0' "
            + "WHERE rp.asset_id = #{assetId}")
    BigDecimal sumPostedCostByAsset(@Param("assetId") Long assetId);

    /** 工单内现有最大行号（追加式登记从 +10 开始），无行时返回 0 */
    @Select("SELECT COALESCE(MAX(line_no), 0) FROM asset_repair_part WHERE repair_id = #{repairId}")
    int maxLineNo(@Param("repairId") Long repairId);
}
