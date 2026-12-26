package com.bory.eam.repair.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.eam.repair.domain.AssetRepairPart;
import com.bory.eam.repair.domain.vo.AssetRepairPartVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
    List<AssetRepairPartVO> selectPartVOs(@Param("repairId") Long repairId);

    /** 工单累计备件成本：只算已过账出库单（design §4.10） */
    BigDecimal sumPostedCostByRepair(@Param("repairId") Long repairId);

    /** 单台设备累计备件成本：只算已过账出库单 */
    BigDecimal sumPostedCostByAsset(@Param("assetId") Long assetId);

    /** 工单内现有最大行号（追加式登记从 +10 开始），无行时返回 0 */
    int maxLineNo(@Param("repairId") Long repairId);
}
