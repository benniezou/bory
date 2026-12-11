package com.bory.inventory.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.vo.MaterialHeldQty;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存预占明细 Mapper
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryReservationMapper extends BaseMapper<InventoryReservation>
{
    /**
     * 行锁读取预占行：释放/核销前锁行，防止并发重复核销。
     */
    InventoryReservation selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按来源单据集合汇总有效预占量（预占 − 已核销，负数按 0），按物料分组。
     * <p>
     * 调用方需自行把来源单据ID分批（每批 500），本查询只做单批聚合。
     * </p>
     */
    List<MaterialHeldQty> sumHeldBySourceDocIds(@Param("sourceDocType") String sourceDocType,
                                                @Param("sourceDocIds") List<Long> sourceDocIds);
}
