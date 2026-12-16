package com.bory.mes.production.service;

import java.time.Duration;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.domain.vo.MrpRunResultVO;
import com.bory.mes.production.mapper.MrpPlanMapper;
import com.bory.mes.production.mapper.MrpPlanRunMapper;
import com.bory.mes.production.mapper.MrpRunLockMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * MRP 批次留痕组件：批次写入/收尾全部走独立事务（REQUIRES_NEW）
 * <p>
 * 为什么必须是独立 Bean：同类自调用不走 Spring 代理，REQUIRES_NEW 会静默失效——
 * 那样引擎一回滚，失败批次也跟着消失，批次历史就失去意义。
 * 为什么不用计划行锁：同步运算会跨三个事务（占用批次 → 引擎 → 收尾），
 * 跨事务持有 mrp_plan 行锁只会互相阻塞；计划内并发仍用 running_run_id 的 CAS。
 * 全局互斥用 mrp_run_lock 固定单行：start 事务内先 select ... for update，
 * 检查 RUNNING、占计划、插批次、写持有者都在锁内完成；收尾与看门狗回收时释放。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Component
public class MrpRunRecorder
{
    /** 可运算的计划状态 */
    private static final String PLAN_ACTIVE = "ACTIVE";

    /** 批次运行中 */
    private static final String RUN_RUNNING = "RUNNING";

    /** 批次成功 */
    private static final String RUN_SUCCESS = "SUCCESS";

    /** 批次失败 */
    private static final String RUN_FAILED = "FAILED";

    /** 触发方式：手动 */
    private static final String RUN_TYPE_MANUAL = "MANUAL";

    /** 触发来源：手动 */
    private static final String TRIGGER_MANUAL = "MANUAL";

    /** 运算模式：全量 */
    private static final String RUN_MODE_FULL = "FULL";

    /** 编码中心规则：批次号 */
    private static final String RULE_RUN = "MRP_RUN";

    /** error_message 列宽 */
    private static final int ERROR_MESSAGE_LIMIT = 1000;

    @Autowired
    private MrpPlanMapper planMapper;

    @Autowired
    private MrpPlanRunMapper runMapper;

    @Autowired
    private MrpRunLockMapper runLockMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    /**
     * 占用并发闸门并落 RUNNING 批次（手动触发）。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public MrpPlanRun start(Long planId, String operator)
    {
        return start(planId, operator, RUN_TYPE_MANUAL, TRIGGER_MANUAL, null, null);
    }

    /**
     * 占用并发闸门并落 RUNNING 批次（带触发溯源，工单事件联动重算用）。
     * <p>
     * 同类的两个重载都标 REQUIRES_NEW：外部调用走代理各自开新事务，
     * 单参版本内部自调用不会重复开事务，而是复用外层已开启的独立事务。
     * </p>
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public MrpPlanRun start(Long planId, String operator, String runType, String triggerSource,
            String triggerBizNo, String affectedItems)
    {
        // 全局互斥：先锁 mrp_run_lock 单行（行锁随本事务提交/回滚释放），
        // 检查、占计划、插批次、写持有者都在临界区内完成，消除旧实现的竞态窗口。
        Long holderRunId = runLockMapper.selectHolderForUpdate();
        if (holderRunId != null)
        {
            MrpPlanRun holder = runMapper.selectById(holderRunId);
            if (holder != null && RUN_RUNNING.equals(holder.getStatus()))
            {
                throw new ServiceException("已有 MRP 运算批次在执行，请稍后再试");
            }
            // 持有者已是终态（进程异常退出未走到释放）→ 视为陈旧持有，继续接管
        }
        // 兜底：历史版本不写闸门表，升级后可能残留 RUNNING 批次
        Long running = runMapper.selectCount(new LambdaQueryWrapper<MrpPlanRun>()
                .eq(MrpPlanRun::getStatus, RUN_RUNNING));
        if (running != null && running > 0)
        {
            throw new ServiceException("已有 MRP 运算批次在执行，请稍后再试");
        }
        Long runId = IdWorker.getId();
        MrpPlan patch = new MrpPlan();
        patch.setUpdateBy(operator);
        int claimed = planMapper.update(patch, new LambdaUpdateWrapper<MrpPlan>()
                .eq(MrpPlan::getId, planId)
                .eq(MrpPlan::getStatus, PLAN_ACTIVE)
                .isNull(MrpPlan::getRunningRunId)
                .set(MrpPlan::getRunningRunId, runId));
        if (claimed == 0)
        {
            // 占用失败：重读计划把原因说清楚，不把「并发」与「停用」混成一句话
            MrpPlan current = planMapper.selectById(planId);
            if (current == null)
            {
                throw new ServiceException("MRP 计划不存在或已删除");
            }
            if (!PLAN_ACTIVE.equals(current.getStatus()))
            {
                throw new ServiceException("计划【" + current.getPlanNo() + "】已停用，不能运算");
            }
            throw new ServiceException("计划【" + current.getPlanNo() + "】正在运算中，请稍后再试");
        }

        MrpPlanRun run = new MrpPlanRun();
        run.setId(runId);
        run.setPlanId(planId);
        run.setRunNo(businessCodeService.generate(RULE_RUN));
        run.setRunType(runType == null ? RUN_TYPE_MANUAL : runType);
        run.setRunMode(RUN_MODE_FULL);
        run.setTriggerSource(triggerSource == null ? TRIGGER_MANUAL : triggerSource);
        run.setTriggerBizNo(triggerBizNo);
        run.setAffectedItems(affectedItems);
        run.setStatus(RUN_RUNNING);
        run.setMoCount(0);
        run.setMaterialCount(0);
        run.setShortageMaterialCount(0);
        run.setCreatedCount(0);
        run.setProductionSuggestionCount(0);
        run.setCostMillis(0L);
        run.setStartTime(LocalDateTime.now());
        run.setDelFlag("0");
        run.setCreateBy(operator);
        run.setUpdateBy(operator);
        runMapper.insert(run);
        if (runLockMapper.hold(runId, planId) == 0)
        {
            // 种子缺失时整笔 REQUIRES_NEW 回滚（含计划 CAS 与批次插入），不留半占状态
            throw new ServiceException("MRP 闸门锁表缺少单行种子（mrp_run_lock.id=1），请执行 20261204 迁移");
        }
        return run;
    }

    /**
     * 成功收尾：回写统计与 SUCCESS，计划改指 latest_run_id 并释放闸门。
     * 闸门释放带「仍等于本批次」条件，避免旧批次收尾把新批次的占用清掉。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void finishSuccess(Long runId, Long planId, MrpRunResultVO result, String operator)
    {
        MrpPlanRun runUpdate = new MrpPlanRun();
        runUpdate.setId(runId);
        runUpdate.setStatus(RUN_SUCCESS);
        runUpdate.setMoCount(result == null ? 0 : result.getMoCount());
        runUpdate.setMaterialCount(result == null ? 0 : result.getMaterialCount());
        runUpdate.setShortageMaterialCount(result == null ? 0 : result.getShortageMaterialCount());
        runUpdate.setCreatedCount(result == null ? 0 : result.getCreatedCount());
        runUpdate.setProductionSuggestionCount(result == null ? 0 : result.getProductionSuggestionCount());
        runUpdate.setCostMillis(result == null ? 0L : result.getCostMillis());
        runUpdate.setFinishTime(LocalDateTime.now());
        runUpdate.setUpdateBy(operator);
        runMapper.updateById(runUpdate);

        MrpPlan planPatch = new MrpPlan();
        planPatch.setUpdateBy(operator);
        planMapper.update(planPatch, new LambdaUpdateWrapper<MrpPlan>()
                .eq(MrpPlan::getId, planId)
                .eq(MrpPlan::getRunningRunId, runId)
                .set(MrpPlan::getRunningRunId, null)
                .set(MrpPlan::getLatestRunId, runId));

        // 带 holder_run_id 条件释放：旧批次收尾不会清掉新批次的持有
        runLockMapper.release(runId);
    }

    /**
     * 失败收尾：写 FAILED + 失败原因并释放闸门；latest_run_id 保持上一次成功批次。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void finishFailure(Long runId, Long planId, Throwable error, String operator)
    {
        MrpPlanRun current = runMapper.selectById(runId);
        long costMillis = current == null || current.getStartTime() == null ? 0L
                : Math.max(0L, Duration.between(current.getStartTime(), LocalDateTime.now()).toMillis());

        MrpPlanRun runUpdate = new MrpPlanRun();
        runUpdate.setId(runId);
        runUpdate.setStatus(RUN_FAILED);
        runUpdate.setCostMillis(costMillis);
        runUpdate.setErrorMessage(truncate(error == null ? null : error.getMessage()));
        runUpdate.setFinishTime(LocalDateTime.now());
        runUpdate.setUpdateBy(operator);
        runMapper.updateById(runUpdate);

        MrpPlan planPatch = new MrpPlan();
        planPatch.setUpdateBy(operator);
        planMapper.update(planPatch, new LambdaUpdateWrapper<MrpPlan>()
                .eq(MrpPlan::getId, planId)
                .eq(MrpPlan::getRunningRunId, runId)
                .set(MrpPlan::getRunningRunId, null));

        runLockMapper.release(runId);
    }

    private String truncate(String message)
    {
        if (message == null || message.isEmpty())
        {
            return "运算失败（无异常信息）";
        }
        return message.length() <= ERROR_MESSAGE_LIMIT ? message : message.substring(0, ERROR_MESSAGE_LIMIT);
    }
}
