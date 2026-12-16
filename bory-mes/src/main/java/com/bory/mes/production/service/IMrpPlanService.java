package com.bory.mes.production.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.domain.vo.MrpPlanVO;

/**
 * MRP 计划与运算批次服务
 * <p>
 * 计划只决定「跑什么」：状态 ACTIVE 才允许运算，停用与删除都保留历史可查。
 * 每次运算留一条 mrp_plan_run 批次，同步执行（HTTP 内跑完），
 * 失败也用独立事务写 FAILED + error_message，前端能在批次历史里看到原因。
 * 并发闸门是 mrp_plan.running_run_id 的 CAS 占用，不跨事务持有行锁。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public interface IMrpPlanService
{
    /**
     * 计划分页（编号/名称模糊，状态精确），带最近成功批次号/状态/时间
     */
    IPage<MrpPlanVO> selectPlanPage(Page<MrpPlan> page, MrpPlan query);

    /**
     * 计划详情（带最近成功批次信息）
     */
    MrpPlanVO selectPlanById(Long id);

    /**
     * 新建计划：计划号由编码中心 MRP_PLAN 发号，状态默认 ACTIVE，类型固定 STANDARD
     */
    MrpPlan createPlan(MrpPlan plan, String operator);

    /**
     * 修改计划：只允许名称/状态/展望期/备注；计划号不可改，运算中禁止改状态
     */
    void updatePlan(MrpPlan plan, String operator);

    /**
     * 删除计划：有批次记录或正在运算的计划拒绝删除（提示改为停用）
     */
    void deletePlans(Long[] ids, String operator);

    /**
     * 立即运算：占用并发闸门 → 留 RUNNING 批次 → 执行全量净需求运算 → 回写统计。
     * 成功返回完整批次；失败抛业务异常，但失败批次已经落库。
     */
    MrpPlanRun runPlan(Long id, String operator);

    /**
     * 立即运算（带触发溯源）：工单事件联动重算时记录触发来源/业务单号/受影响物料。
     * runMode 仍为 FULL（复用全量展开引擎，增量仅落在 triggerSource 语义上）。
     */
    MrpPlanRun runPlan(Long id, String operator, String runType, String triggerSource,
            String triggerBizNo, String affectedItems);

    /**
     * 批次分页（按计划/状态过滤，开始时间倒序）
     */
    IPage<MrpPlanRun> selectRunPage(Page<MrpPlanRun> page, Long planId, String status);

    /**
     * 批次详情
     */
    MrpPlanRun selectRunById(Long id);
}
