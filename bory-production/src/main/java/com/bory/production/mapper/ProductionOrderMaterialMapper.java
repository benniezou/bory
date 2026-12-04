package com.bory.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.ProductionOrderMaterial;
import com.bory.production.domain.vo.MaterialQtySumVO;
import com.bory.production.domain.vo.MrpRequirementVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 生产工单用料 Mapper
 * <p>
 * 两条自定义聚合供 MRP 使用：未结案工单的物料毛需求与参与运算的工单数。
 * 未结案 = RELEASED / IN_PROGRESS / PARTIAL_COMPLETED，草稿与已完工/已作废不计，
 * 口径与全量净需求一致；聚合为普通快照读（不加 FOR UPDATE），避免长时间锁住用料表，
 * 重复建议由「扣除已占用建议量与有效预占量」兜底。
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
    @Delete("delete from production_order_material where mo_id = #{moId}")
    int deleteByMoIdPhysical(@Param("moId") Long moId);

    /**
     * 未结案工单的物料毛需求：Σ(需求 − 已领 + 已退)，退料视为需要重新补领。
     */
    @Select("select m.material_id as materialId, "
            + "       max(m.material_code) as materialCode, "
            + "       max(m.material_name) as materialName, "
            + "       max(m.base_unit_id) as baseUnitId, "
            + "       max(m.base_uom) as baseUom, "
            + "       sum(greatest(m.required_qty - m.issued_qty + m.returned_qty, 0)) as grossReqQty, "
            + "       min(o.plan_end_date) as requiredDate, "
            + "       count(distinct o.id) as moCount "
            + "  from production_order_material m "
            + "  join production_order o on o.id = m.mo_id and o.del_flag = '0' "
            + "       and o.mo_status in ('RELEASED','IN_PROGRESS','PARTIAL_COMPLETED') "
            + " where m.del_flag = '0' "
            + " group by m.material_id "
            + "having sum(greatest(m.required_qty - m.issued_qty + m.returned_qty, 0)) > 0 "
            + " order by grossReqQty desc, materialCode")
    List<MrpRequirementVO> selectOpenRequirements();

    /**
     * 未结案工单的物料毛需求明细：按「工单 + 物料」分组，保留工单号用于需求树溯源。
     * <p>
     * P4b 引擎的顶层需求入口：同一物料来自多张工单时不再合并，展开后的子件行
     * 通过 parent_id 挂到对应顶层行，缺口仍按物料聚合生成建议。
     * </p>
     */
    @Select("select m.mo_id as moId, "
            + "       o.mo_no as moNo, "
            + "       m.material_id as materialId, "
            + "       max(m.material_code) as materialCode, "
            + "       max(m.material_name) as materialName, "
            + "       max(m.base_unit_id) as baseUnitId, "
            + "       max(m.base_uom) as baseUom, "
            + "       sum(greatest(m.required_qty - m.issued_qty + m.returned_qty, 0)) as grossReqQty, "
            + "       min(o.plan_end_date) as requiredDate "
            + "  from production_order_material m "
            + "  join production_order o on o.id = m.mo_id and o.del_flag = '0' "
            + "       and o.mo_status in ('RELEASED','IN_PROGRESS','PARTIAL_COMPLETED') "
            + " where m.del_flag = '0' "
            + " group by m.mo_id, o.mo_no, m.material_id "
            + "having sum(greatest(m.required_qty - m.issued_qty + m.returned_qty, 0)) > 0 "
            + " order by o.mo_no, m.material_id")
    List<MrpRequirementVO> selectOpenRequirementLines();

    /**
     * 未结案工单已锁定但未领的物料量：来源为生产工单的有效预占（预占量 − 已核销量）。
     * <p>
     * 净需求要把它当作在途供应扣掉，否则下达时已锁住的那部分会被重复建议采购。
     * </p>
     */
    @Select("select r.material_id as materialId, "
            + "       sum(greatest(r.reserved_qty - r.fulfilled_qty, 0)) as qty "
            + "  from inv_reservation r "
            + "  join production_order o on o.id = r.source_doc_id and o.del_flag = '0' "
            + "       and o.mo_status in ('RELEASED','IN_PROGRESS','PARTIAL_COMPLETED') "
            + " where r.del_flag = '0' and r.source_doc_type = 'PRODUCTION_ORDER' "
            + "       and r.status in ('ACTIVE','PARTIAL') "
            + " group by r.material_id")
    List<MaterialQtySumVO> selectActiveLockedQty();

    /**
     * 参与 MRP 运算的未结案工单数。
     */
    @Select("select count(*) from production_order "
            + "where del_flag = '0' and mo_status in ('RELEASED','IN_PROGRESS','PARTIAL_COMPLETED')")
    int countOpenOrders();
}
