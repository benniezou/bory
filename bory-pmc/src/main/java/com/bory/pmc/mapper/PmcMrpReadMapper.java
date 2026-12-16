package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.vo.PmcShortageSumVO;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.domain.MrpShortage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * MRP 结果只读查询 Mapper（PMC 复用 MRP 计算结果，不另建缺料/建议表）
 * <p>
 * 这里只查 bory-production 的服务接口没有暴露的读法：PMC 需要在引擎路径上
 * 直接拿「当前启用计划 + 其最近成功批次」，而 {@code IMrpPlanService} 只提供分页与按ID查询；
 * 缺料汇总（按物料合并）也是 PMC 页面特有形态，MRP 侧只有逐行明细。
 * 采购/生产建议的分页一律复用 {@code IMrpService} / {@code IMrpProductionSuggestionService}，
 * 不在此重复实现。
 * </p>
 * <p>
 * 返回类型直接复用 production 的实体（MrpPlan/MrpPlanRun/MrpShortage）：
 * 这些表归 production 所有，PMC 只读不写，复制一份同构 VO 只会让口径漂移。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcMrpReadMapper
{
    /**
     * 当前启用中的 MRP 计划（库里最多一张 ACTIVE）。为空表示 MRP 尚未启用，PMC 的缺料视图应提示先建计划。
     */
    MrpPlan selectActivePlan();

    /**
     * 指定计划最近一次成功的运算批次；无成功批次返回 null。
     */
    MrpPlanRun selectLatestSuccessRun(@Param("planId") Long planId);

    /**
     * 批次缺料按物料汇总（缺料量合计 + 最早需求日），缺料量倒序。
     */
    List<PmcShortageSumVO> selectShortageSummary(@Param("planRunId") Long planRunId);

    /**
     * 批次缺料明细分页（物料编码/名称模糊），供 PMC 下钻到 MRP 行级结果。
     */
    IPage<MrpShortage> selectShortagePage(Page<MrpShortage> page, @Param("planRunId") Long planRunId,
            @Param("materialKeyword") String materialKeyword);
}
