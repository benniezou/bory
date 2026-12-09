package com.bory.pmc.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcKitCheck;
import com.bory.pmc.domain.PmcKitCheckLine;
import com.bory.pmc.domain.vo.PmcKitCheckLineVO;
import com.bory.pmc.domain.vo.PmcKitCheckVO;
import com.bory.pmc.domain.vo.PmcKitRunResultVO;

/**
 * PMC 多工单按优先级模拟齐套服务
 * <p>
 * 齐套是执行层检查：针对具体生产工单的待领用料，按「优先级+交期」把共享供应池
 * 依次分配，回答「这批工单照现在能动的料，谁能在需求日前配齐」。
 * 与 MRP 计划层缺料（净需求快照）关联但不合并：MRP 说计划缺口，本服务说工单可执行性。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcKitCheckService
{
    /**
     * 执行一次齐套检查：圈定工单 → 装载共享供应池 → 按优先级逐单逐行分配 → 落检查单与明细。
     * 只算不调：全程不写 inv_reservation / inv_balance，不改工单状态。
     * <p>
     * 两种检查类型：SIMULATION 模拟齐套圈全部在执行工单；RELEASE 下达复核只圈草稿（DRAFT）工单，
     * 回答「这些单照现在能动的料，现在下达够不够」，下达动作仍由生产模块执行。
     * </p>
     *
     * @param scopeType   ALL全部 / SITE按车间 / SCHEDULE按排程计划
     * @param scopeRefId  SITE 传 site.id，SCHEDULE 传 pmc_schedule_plan.id，ALL 传 null
     * @param checkType   SIMULATION（默认，空值等价）/ RELEASE
     * @param operator    操作人
     * @return 本次检查汇总结果
     */
    PmcKitRunResultVO run(String scopeType, Long scopeRefId, String checkType, String operator);

    /**
     * 检查单分页（单号模糊、状态精确、检查时点区间），时间倒序。
     *
     * @param beginTime 检查时点起（yyyy-MM-dd，可空）
     * @param endTime   检查时点止（yyyy-MM-dd，可空）
     */
    IPage<PmcKitCheckVO> selectCheckPage(Page<PmcKitCheck> page, String checkNo, String status,
            String beginTime, String endTime);

    /**
     * 检查单详情（含明细行数统计）。
     */
    PmcKitCheckVO selectCheckById(Long id);

    /**
     * 检查明细行分页：可按行状态过滤、物料编码/名称关键字模糊，
     * 每行附带由 remark 还原的供应来源明细 items 与预计齐套日。
     */
    IPage<PmcKitCheckLineVO> selectLinePage(Page<PmcKitCheckLine> page, Long checkId,
            String lineStatus, String materialKeyword);
}
