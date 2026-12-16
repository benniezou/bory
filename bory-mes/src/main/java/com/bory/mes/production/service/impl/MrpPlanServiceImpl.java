package com.bory.mes.production.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.domain.vo.MrpPlanVO;
import com.bory.mes.production.domain.vo.MrpRunResultVO;
import com.bory.mes.production.mapper.MrpPlanMapper;
import com.bory.mes.production.mapper.MrpPlanRunMapper;
import com.bory.mes.production.service.IMrpPlanService;
import com.bory.mes.production.service.IMrpService;
import com.bory.mes.production.service.MrpRunRecorder;
import com.bory.mes.production.service.MrpWriteGuard;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysDeleteLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * MRP 计划与运算批次服务实现
 * <p>
 * 运算编排不在本类开事务：占用批次、引擎、收尾是三个独立事务，
 * 顺序是「REQUIRES_NEW 占闸门 → 引擎事务 → REQUIRES_NEW 收尾」。
 * 这样失败时引擎数据回滚、批次留痕保留，且不会跨事务持有计划行锁。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Service
public class MrpPlanServiceImpl implements IMrpPlanService
{
    private static final Logger log = LoggerFactory.getLogger(MrpPlanServiceImpl.class);

    /** 计划状态：启用 */
    private static final String PLAN_ACTIVE = "ACTIVE";

    /** 计划状态：停用 */
    private static final String PLAN_INACTIVE = "INACTIVE";

    /** 计划类型：标准（本期唯一取值） */
    private static final String PLAN_TYPE_STANDARD = "STANDARD";

    /** 编码中心规则：计划号 */
    private static final String RULE_PLAN = "MRP_PLAN";

    /** 计划名称列宽 */
    private static final int PLAN_NAME_LIMIT = 128;

    @Autowired
    private MrpPlanMapper planMapper;

    @Autowired
    private MrpPlanRunMapper runMapper;

    @Autowired
    private IMrpService mrpService;

    @Autowired
    private MrpRunRecorder runRecorder;

    @Autowired
    private MrpWriteGuard writeGuard;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Override
    public IPage<MrpPlanVO> selectPlanPage(Page<MrpPlan> page, MrpPlan query)
    {
        MrpPlan q = query == null ? new MrpPlan() : query;
        LambdaQueryWrapper<MrpPlan> wrapper = new LambdaQueryWrapper<MrpPlan>()
                .like(StringUtils.hasText(q.getPlanNo()), MrpPlan::getPlanNo, q.getPlanNo())
                .like(StringUtils.hasText(q.getPlanName()), MrpPlan::getPlanName, q.getPlanName())
                .eq(StringUtils.hasText(q.getStatus()), MrpPlan::getStatus, q.getStatus())
                .orderByDesc(MrpPlan::getId);
        IPage<MrpPlan> pageResult = planMapper.selectPage(page, wrapper);
        Page<MrpPlanVO> voPage = new Page<>(pageResult.getCurrent(), pageResult.getSize(), pageResult.getTotal());
        voPage.setRecords(toVoList(pageResult.getRecords()));
        return voPage;
    }

    @Override
    public MrpPlanVO selectPlanById(Long id)
    {
        MrpPlan plan = requirePlan(id);
        return toVoList(List.of(plan)).get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MrpPlan createPlan(MrpPlan plan, String operator)
    {
        if (plan == null)
        {
            throw new ServiceException("计划信息不能为空");
        }
        validatePlanName(plan.getPlanName());
        validateHorizon(plan.getHorizonStart(), plan.getHorizonEnd());

        String status = StringUtils.hasText(plan.getStatus()) ? plan.getStatus() : PLAN_ACTIVE;
        MrpPlan entity = new MrpPlan();
        entity.setPlanNo(businessCodeService.generate(RULE_PLAN));
        entity.setPlanName(plan.getPlanName().trim());
        entity.setPlanType(PLAN_TYPE_STANDARD);
        entity.setHorizonStart(plan.getHorizonStart());
        entity.setHorizonEnd(plan.getHorizonEnd());
        entity.setStatus(status);
        entity.setRemark(plan.getRemark());
        entity.setDelFlag("0");
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        // 最多一张 ACTIVE：新建即启用时自动停用其它启用计划（有其它计划在运算则拒绝）
        if (PLAN_ACTIVE.equals(status))
        {
            deactivateOtherActivePlans(null, operator);
        }
        try
        {
            planMapper.insert(entity);
        }
        catch (DuplicateKeyException e)
        {
            // uk_plan_active 兜底并发：两个请求同时启用只会有一个成功
            throw new ServiceException("已存在启用中的 MRP 计划或计划号冲突，请刷新后重试");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePlan(MrpPlan plan, String operator)
    {
        if (plan == null || plan.getId() == null)
        {
            throw new ServiceException("计划ID不能为空");
        }
        MrpPlan current = requirePlan(plan.getId());
        validatePlanName(plan.getPlanName());
        validateHorizon(plan.getHorizonStart(), plan.getHorizonEnd());
        String status = StringUtils.hasText(plan.getStatus()) ? plan.getStatus() : current.getStatus();
        if (!PLAN_ACTIVE.equals(status) && !PLAN_INACTIVE.equals(status))
        {
            throw new ServiceException("计划状态只能是 ACTIVE 或 INACTIVE");
        }
        if (current.getRunningRunId() != null && !PLAN_ACTIVE.equals(status))
        {
            throw new ServiceException("计划【" + current.getPlanNo() + "】正在运算中，不能停用");
        }
        // 最多一张 ACTIVE：目标为启用且当前不是启用时，先停用其它（有其它计划在运算则拒绝）
        if (PLAN_ACTIVE.equals(status) && !PLAN_ACTIVE.equals(current.getStatus()))
        {
            deactivateOtherActivePlans(current.getId(), operator);
        }

        MrpPlan patch = new MrpPlan();
        patch.setUpdateBy(operator);
        try
        {
            planMapper.update(patch, new LambdaUpdateWrapper<MrpPlan>()
                    .eq(MrpPlan::getId, current.getId())
                    .set(MrpPlan::getPlanName, plan.getPlanName().trim())
                    .set(MrpPlan::getStatus, status)
                    .set(MrpPlan::getHorizonStart, plan.getHorizonStart())
                    .set(MrpPlan::getHorizonEnd, plan.getHorizonEnd())
                    .set(MrpPlan::getRemark, plan.getRemark()));
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("已存在启用中的 MRP 计划，请刷新后重试");
        }
    }

    /**
     * 停用其它 ACTIVE 计划，保证库里最多一张启用计划（联动重算按唯一启用计划取数）。
     * 有其它计划正在运算时拒绝切换，避免运算中的计划被半路停用。
     */
    private void deactivateOtherActivePlans(Long excludeId, String operator)
    {
        List<MrpPlan> actives = planMapper.selectList(new LambdaQueryWrapper<MrpPlan>()
                .eq(MrpPlan::getStatus, PLAN_ACTIVE)
                .ne(excludeId != null, MrpPlan::getId, excludeId));
        for (MrpPlan active : actives)
        {
            if (active.getRunningRunId() != null)
            {
                throw new ServiceException("计划【" + active.getPlanNo()
                        + "】正在运算中，暂不能切换启用计划，请稍后再试");
            }
        }
        if (actives.isEmpty())
        {
            return;
        }
        MrpPlan patch = new MrpPlan();
        patch.setUpdateBy(operator);
        planMapper.update(patch, new LambdaUpdateWrapper<MrpPlan>()
                .eq(MrpPlan::getStatus, PLAN_ACTIVE)
                .ne(excludeId != null, MrpPlan::getId, excludeId)
                .set(MrpPlan::getStatus, PLAN_INACTIVE));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePlans(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的计划");
        }
        for (Long id : ids)
        {
            MrpPlan plan = requirePlan(id);
            if (plan.getRunningRunId() != null)
            {
                throw new ServiceException("计划【" + plan.getPlanNo() + "】正在运算中，不能删除");
            }
            Long runCount = runMapper.selectCount(new LambdaQueryWrapper<MrpPlanRun>()
                    .eq(MrpPlanRun::getPlanId, id));
            if (runCount != null && runCount > 0)
            {
                throw new ServiceException("计划【" + plan.getPlanNo() + "】已有 " + runCount
                        + " 条批次记录，不能删除，请改为停用");
            }
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", plan.getId());
            snapshot.put("planNo", plan.getPlanNo());
            snapshot.put("planName", plan.getPlanName());
            snapshot.put("planType", plan.getPlanType());
            snapshot.put("status", plan.getStatus());
            deleteLogService.record("MES", "MRP_PLAN", plan.getId(), plan.getPlanNo(),
                    snapshot, null, operator);
            // 删除前清理同计划号的历史删除行，避免 uk_plan_no 二次软删 1062
            planMapper.purgeDeletedPlanKeys(List.of(id));
            planMapper.deleteById(id);
        }
    }

    @Override
    public MrpPlanRun runPlan(Long id, String operator)
    {
        return runPlan(id, operator, "MANUAL", "MANUAL", null, null);
    }

    @Override
    public MrpPlanRun runPlan(Long id, String operator, String runType, String triggerSource,
            String triggerBizNo, String affectedItems)
    {
        if (id == null)
        {
            throw new ServiceException("MRP 计划ID不能为空");
        }
        // 灰度闸门放在服务层：手动运算与工单事件联动重算统一受控
        writeGuard.checkWritable();
        // 占用闸门与批次落库是独立事务；占用失败（不存在/停用/并发）在这里直接抛出
        MrpPlanRun run = runRecorder.start(id, operator, runType, triggerSource, triggerBizNo, affectedItems);
        try
        {
            MrpRunResultVO result = mrpService.runGlobalMrp(operator, run.getId());
            runRecorder.finishSuccess(run.getId(), id, result, operator);
            return selectRunById(run.getId());
        }
        catch (Exception e)
        {
            try
            {
                runRecorder.finishFailure(run.getId(), id, e, operator);
            }
            catch (Exception ignored)
            {
                // 收尾失败不覆盖原始异常：闸门占用会在下次运算时因 running_run_id 非空被拒绝，
                // 需要人工把该计划的 running_run_id 清空（排查线索是批次仍为 RUNNING）
                log.error("MRP 失败收尾写入失败，批次可能残留 RUNNING 并占用闸门 runId={}: {}",
                        run.getId(), ignored.getMessage(), ignored);
            }
            if (e instanceof ServiceException serviceException)
            {
                throw serviceException;
            }
            throw new ServiceException("MRP 运算失败：" + e.getMessage());
        }
    }

    @Override
    public IPage<MrpPlanRun> selectRunPage(Page<MrpPlanRun> page, Long planId, String status)
    {
        LambdaQueryWrapper<MrpPlanRun> wrapper = new LambdaQueryWrapper<MrpPlanRun>()
                .eq(planId != null, MrpPlanRun::getPlanId, planId)
                .eq(StringUtils.hasText(status), MrpPlanRun::getStatus, status)
                .orderByDesc(MrpPlanRun::getStartTime)
                .orderByDesc(MrpPlanRun::getId);
        return runMapper.selectPage(page, wrapper);
    }

    @Override
    public MrpPlanRun selectRunById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("批次ID不能为空");
        }
        MrpPlanRun run = runMapper.selectById(id);
        if (run == null)
        {
            throw new ServiceException("MRP 运算批次不存在");
        }
        return run;
    }

    private MrpPlan requirePlan(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("MRP 计划ID不能为空");
        }
        MrpPlan plan = planMapper.selectById(id);
        if (plan == null)
        {
            throw new ServiceException("MRP 计划不存在或已删除");
        }
        return plan;
    }

    private void validatePlanName(String planName)
    {
        if (!StringUtils.hasText(planName))
        {
            throw new ServiceException("计划名称不能为空");
        }
        if (planName.trim().length() > PLAN_NAME_LIMIT)
        {
            throw new ServiceException("计划名称不能超过 " + PLAN_NAME_LIMIT + " 个字符");
        }
    }

    private void validateHorizon(LocalDate start, LocalDate end)
    {
        if (start != null && end != null && end.isBefore(start))
        {
            throw new ServiceException("展望期结束日期不能早于开始日期");
        }
    }

    /**
     * 计划转 VO 并批量回填最近成功批次：列表 N+1 查询会随页大小线性放大，这里只查一次。
     */
    private List<MrpPlanVO> toVoList(List<MrpPlan> plans)
    {
        List<MrpPlanVO> result = new ArrayList<>();
        if (plans == null || plans.isEmpty())
        {
            return result;
        }
        List<Long> runIds = plans.stream().map(MrpPlan::getLatestRunId).filter(Objects::nonNull).distinct().toList();
        Map<Long, MrpPlanRun> runById = new LinkedHashMap<>();
        if (!runIds.isEmpty())
        {
            for (MrpPlanRun run : runMapper.selectBatchIds(runIds))
            {
                runById.put(run.getId(), run);
            }
        }
        for (MrpPlan plan : plans)
        {
            MrpPlanVO vo = new MrpPlanVO();
            vo.setId(plan.getId());
            vo.setPlanNo(plan.getPlanNo());
            vo.setPlanName(plan.getPlanName());
            vo.setPlanType(plan.getPlanType());
            vo.setHorizonStart(plan.getHorizonStart());
            vo.setHorizonEnd(plan.getHorizonEnd());
            vo.setRunningRunId(plan.getRunningRunId());
            vo.setLatestRunId(plan.getLatestRunId());
            vo.setStatus(plan.getStatus());
            vo.setRemark(plan.getRemark());
            vo.setCreateBy(plan.getCreateBy());
            vo.setGmtCreate(plan.getGmtCreate());
            vo.setUpdateBy(plan.getUpdateBy());
            vo.setGmtModified(plan.getGmtModified());
            vo.setRunning(plan.getRunningRunId() != null);
            MrpPlanRun latest = plan.getLatestRunId() == null ? null : runById.get(plan.getLatestRunId());
            if (latest != null)
            {
                vo.setLatestRunNo(latest.getRunNo());
                vo.setLatestRunStatus(latest.getStatus());
                vo.setLatestRunTime(latest.getStartTime());
            }
            result.add(vo);
        }
        return result;
    }
}
