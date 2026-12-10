package com.bory.pmc.mapper;

import java.util.List;

import com.bory.pmc.domain.vo.PmcSupplySumVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 供应来源只读查询 Mapper（跨模块读表）
 * <p>
 * 先例：bory-production 的 MrpSourceMapper 同样跨模块 join inv_reservation 聚合，
 * 这里集中承载 MPS 净需求与齐套模拟需要的供应查询，避免在循环里逐物料查库。
 * 物料集合一律由调用方分批传入（每批 500 个），不提供全表扫描入口。
 * </p>
 * <p>
 * 与 MRP 供应池的口径差异（有意为之，不是遗漏）：
 * <ul>
 * <li>多一类委外在途（os_order / os_order_detail），MRP 供应池不含委外；</li>
 * <li>工单剩余产出包含全部未结案工单（含销售/手工建的 DRAFT 单），
 *     MRP 只认 mrp_suggestion_id 非空的工单——因为 MRP 认为销售/手工工单的产出属履约交付，
 *     而 MPS 恰恰要统筹这些产出，否则会把已在产的量再排一遍；</li>
 * <li>不含 MRP 建议量：MPS 在计划层，建议是 MRP 在需求层的产物，两者不同尺度不做互相引用。</li>
 * </ul>
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcSupplySourceMapper
{
    /**
     * 在途采购按物料汇总：已审核（audit_status=2）、未完成（po_status 0待执行/1部分到货）且未收完的行。
     * 与 MRP 同口径：库里存在 2015 年起的历史未关单，必须用到货日时间窗裁剪；未填到货日的行视为有效。
     */
    List<PmcSupplySumVO> selectPoInTransit(@Param("materialIds") List<Long> materialIds,
            @Param("windowDays") int windowDays);

    /**
     * 委外在途按物料汇总：已审核/执行中的委外单，明细行 PENDING 且计划量未收完。
     * 可分配量取 plan_qty − received_qty（收货即入库，不再是在途）。
     */
    List<PmcSupplySumVO> selectOsInTransit(@Param("materialIds") List<Long> materialIds,
            @Param("windowDays") int windowDays);

    /**
     * 全部未结案工单的剩余产出按物料汇总（plan_qty − completed_qty），含 DRAFT。
     * 这是 MPS 与 MRP 供应口径的主要差异，见类注释。
     */
    List<PmcSupplySumVO> selectWorkOrderOutput(@Param("materialIds") List<Long> materialIds);

    /**
     * 已由其它 MPS 计划占用的产量按物料汇总：只认已审核/已下达计划中未关闭的行。
     * 两处排除缺一不可：本轮重算必须排除自身计划（excludePlanId），否则第二次运算会把第一轮
     * 的计划量当成供应扣掉；已下推成工单的行也不再算 MPS 量，改由 selectWorkOrderOutput
     * 的工单剩余产出接管，否则同一批产量被扣两次，净需求虚低。
     */
    List<PmcSupplySumVO> selectMpsCommittedQty(@Param("materialIds") List<Long> materialIds,
            @Param("excludePlanId") Long excludePlanId);
}
