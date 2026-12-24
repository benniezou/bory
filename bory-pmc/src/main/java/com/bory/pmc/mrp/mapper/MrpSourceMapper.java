package com.bory.pmc.mrp.mapper;

import java.util.List;

import com.bory.pmc.mrp.domain.vo.MrpBomItemRowVO;
import com.bory.pmc.mrp.domain.vo.MrpRequirementVO;
import com.bory.pmc.mrp.domain.vo.MrpSupplySumVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * MRP 引擎源数据只读查询 Mapper
 * <p>
 * 库存表（inv_*）一律经 bory-inventory 服务读取，本 Mapper 不再直连预占/余额表；
 * 这里集中承载引擎需要的三类读查询，避免在循环里逐物料查库：
 * 默认已发布 BOM 展开行、在途采购、已占用建议。
 * 物料集合一律由调用方分批传入（每批 500 个），不提供全表扫描入口。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface MrpSourceMapper
{
    /**
     * 按父件批量取默认已发布制造 BOM 的子件行。
     * <p>
     * 只认抹掉草稿/归档/非默认版本后的唯一生效版本；BOM 头与行均无逻辑删除
     * （行表物理删除），头表 del_flag 由条件显式过滤。
     * </p>
     */
    List<MrpBomItemRowVO> selectDefaultBomItemsByParents(@Param("parentIds") List<Long> parentIds);

    /**
     * 在途采购按物料汇总：已生效、未完成（待执行/部分到货）且未收完的行。
     * <p>
     * 库里存在 2015 年起的历史在途单据（2.3 万行），必须用到货日期时间窗裁剪，
     * 否则十几年前的未关单会把真实缺口全部掩掉；未填到货日的行视为有效。
     * </p>
     */
    List<MrpSupplySumVO> selectPoInTransit(@Param("materialIds") List<Long> materialIds,
            @Param("windowDays") int windowDays);

    /**
     * 已占用建议按物料汇总：OPEN + 已转采购申请且申请未删（口径与 P4a 扣减一致），
     * 重跑时不重复建议；申请被删除后缺口自动重新浮现。
     */
    List<MrpSupplySumVO> selectClaimedSuggestions(@Param("materialIds") List<Long> materialIds);

    /**
     * 未下推的生产建议按物料汇总：OPEN 建议是已承诺但未建单的产出，
     * 必须回补为供应，否则每轮重跑都会重复建议同一制造件。
     */
    List<MrpSupplySumVO> selectOpenProductionSuggestions(@Param("materialIds") List<Long> materialIds);

    /**
     * MRP 下推工单的剩余产出按物料汇总（计划量 − 已完工入库量）。
     * <p>
     * 只统计 mrp_suggestion_id 非空的工单：销售/手工建单的产出是履约交付，
     * 不能当作可分配供应。建议转工单后 OPEN 供应失效，由本查询接管，
     * 完工入库后剩余量自然归零，改由库存接手，不重复计算。
     * </p>
     */
    List<MrpSupplySumVO> selectMrpWorkOrderSupply(@Param("materialIds") List<Long> materialIds);

    /**
     * 未结案工单的物料毛需求：Σ(需求 − 已领 + 已退)，退料视为需要重新补领。
     */
    List<MrpRequirementVO> selectOpenRequirements();

    /**
     * 未结案工单的物料毛需求明细：按「工单 + 物料」分组，保留工单号用于需求树溯源。
     * <p>
     * P4b 引擎的顶层需求入口：同一物料来自多张工单时不再合并，展开后的子件行
     * 通过 parent_id 挂到对应顶层行，缺口仍按物料聚合生成建议。
     * </p>
     */
    List<MrpRequirementVO> selectOpenRequirementLines();

    /**
     * 参与 MRP 运算的未结案工单数。
     */
    int countOpenOrders();
}
