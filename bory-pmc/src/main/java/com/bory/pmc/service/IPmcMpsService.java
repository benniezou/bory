package com.bory.pmc.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.PmcMpsPlan;
import com.bory.pmc.domain.vo.PmcMpsCalcResultVO;
import com.bory.pmc.domain.vo.PmcMpsLineVO;
import com.bory.pmc.domain.vo.PmcMpsPlanVO;

/**
 * PMC 主生产计划（MPS）服务
 * <p>
 * MPS 只做计划层产销平衡：把需求池的毛需求按期间切桶，用共享供应池算净需求并留 pegging 关系。
 * 不做物料需求展开（BOM 展开、缺料、采购/生产建议一律复用 MRP 现有读接口），
 * 也不建库存流水、采购申请、工单——那些属排程/齐套切片与 production、purchase 模块。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcMpsService
{
    /**
     * 计划分页列表（计划号/名称模糊，状态精确），带行数与净需求合计的批量回填。
     */
    IPage<PmcMpsPlanVO> selectPlanPage(Page<PmcMpsPlan> page, PmcMpsPlan query);

    /**
     * 计划详情（含行汇总）。
     */
    PmcMpsPlanVO selectPlanById(Long id);

    /**
     * 新建计划：计划号走编码中心 PMC_MPS_PLAN，状态恒为 DRAFT（审核是独立动作）。
     *
     * @return 落库后的计划（含发号得到的 planNo 与雪花 id）
     */
    PmcMpsPlan createPlan(PmcMpsPlan plan, String operator);

    /**
     * 修改计划：仅 DRAFT 可改，且只能改名称/期间类型/展望期/备注；
     * 改了期间口径必须重算，否则行数据的期间边界与计划头不一致。
     */
    void updatePlan(PmcMpsPlan plan, String operator);

    /**
     * 删除计划：仅 DRAFT，且不存在 SCHEDULED/ORDERED 行；连带清理本计划的行与 pegging 关系。
     */
    void deletePlans(Long[] ids, String operator);

    /**
     * 净需求运算（重算幂等，见实现类口径说明）。
     */
    PmcMpsCalcResultVO calc(Long planId, String operator);

    /**
     * 按计划取 MPS 明细行，附每行的 pegging 需求单号（批量回填，无 N+1）。
     */
    List<PmcMpsLineVO> selectLinesByPlan(Long planId);

    /**
     * 改行：仅 DRAFT 行，允许改 planQty（≥ 0）与 remark。
     */
    void updateLine(PmcMpsLine line, String operator);

    /**
     * 审核：计划 DRAFT → APPROVED，行 DRAFT → APPROVED，写审核人/审核时间。
     * 至少一行的 planQty &gt; 0 才允许审核（空计划审核无意义，且下游排程会拿到零量任务）。
     */
    void approve(Long planId, String operator);
}
