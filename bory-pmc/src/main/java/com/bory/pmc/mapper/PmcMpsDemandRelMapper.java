package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcMpsDemandRel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC MPS 需求挂钩（pegging）Mapper
 * <p>
 * pmc_mps_demand_rel 无 del_flag，重算时按 mps_line_id 整批物理替换，读写都走 BaseMapper
 * （实体列与表列同名，无需 XML）。本接口自定义 SQL 只有两条，且都写 pmc_demand_line.line_status：
 * {@link #updateDemandLineStatus}（OPEN 起步的升级）与 {@link #resetDemandLineStatus}（取消行后的回落）。
 * pmc_demand_line 的实体归属需求切片，但 line_status 的排产语义（OPEN → PARTIAL/PLANNED）
 * 按 DDL 注释「由 MPS 分配服务单点维护」——两个写入口都留在 MPS 侧本 Mapper 内，不去改别人的 Mapper。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcMpsDemandRelMapper extends BaseMapper<PmcMpsDemandRel>
{
    /**
     * pmc_demand_line.line_status 的唯一业务写入口（OPEN → PARTIAL / PLANNED）。
     * <p>
     * SQL 里带 {@code line_status = 'OPEN'} 守卫，有两个作用：
     * 一是重算幂等——已判过 PLANNED 的行不会被本轮降级回 PARTIAL；
     * 二是与需求切片的边界清晰——CLOSED（人工关闭）行永不改写，OPEN 之外也不越权覆盖。
     * 判定标准是「剩余未覆盖量」：本计划新分配量 + 其它计划已挂钩量 ≥ 需求量则 PLANNED，否则 PARTIAL。
     * </p>
     *
     * @param lineIds      要改状态的需求明细行ID（非空，单批 ≤ 500）
     * @param targetStatus 目标状态（PARTIAL / PLANNED）
     * @param operator     操作人（写 update_by；create_by 由需求切片负责，本方法不碰）
     * @return 实际更新行数（小于入参行数属正常：并发下已被别处改写）
     */
    int updateDemandLineStatus(@Param("lineIds") List<Long> lineIds, @Param("targetStatus") String targetStatus,
            @Param("operator") String operator);

    /**
     * 需求行的已覆盖量合计（跨所有 MPS 计划，按 demand_line_id 汇总）。
     * <p>
     * 返回类型借用 {@link PmcMpsDemandRel}：只填 demandLineId 与 allocatedQty（allocatedQty = SUM），
     * 该聚合行不落库，因此不需要新 VO；借用实体比返回 Map 更能约束列名漂移。
     * </p>
     */
    List<PmcMpsDemandRel> sumAllocatedQtyByDemandLineIds(@Param("demandLineIds") List<Long> demandLineIds);

    /**
     * pegging 释放后的需求行状态回落（PLANNED/PARTIAL → PARTIAL/OPEN）。
     * <p>
     * 与 {@link #updateDemandLineStatus} 的区别：那条只做 OPEN 起步的升级（重算幂等），
     * 本方法按「删除挂钩后重新汇总量」直接落目标状态，用于取消 MPS 行时的覆盖量回退；
     * 守卫 {@code line_status <> 'CLOSED'} 保证人工关闭的需求行永不被改写。
     * 两者同属 pmc_demand_line.line_status 的业务写入口，都留在本 Mapper 内。
     * </p>
     *
     * @param lineIds      需求明细行ID（非空，单批 ≤ 500）
     * @param targetStatus 目标状态（OPEN / PARTIAL / PLANNED）
     * @param operator     操作人
     * @return 实际更新行数
     */
    int resetDemandLineStatus(@Param("lineIds") List<Long> lineIds, @Param("targetStatus") String targetStatus,
            @Param("operator") String operator);
}
