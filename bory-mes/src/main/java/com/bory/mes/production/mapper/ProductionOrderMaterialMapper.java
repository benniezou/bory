package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 生产工单用料 Mapper
 * <p>
 * 未结案工单的物料毛需求聚合（毛需求快照/明细/工单数）已随 MRP 迁入 bory-pmc
 * （com.bory.pmc.mrp.mapper.MrpSourceMapper）。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface ProductionOrderMaterialMapper extends BaseMapper<ProductionOrderMaterial>
{
    /**
     * 物理删除某工单的全部用料行：仅用于草稿工单编辑重建。
     * <p>
     * 唯一键 uk_mom_line 是 (mo_id, line_no)，逻辑删除会把旧行留在表里导致同号行插入失败，
     * 因此草稿整单替换必须物理删除。
     * </p>
     */
    int deleteByMoIdPhysical(@Param("moId") Long moId);
}
