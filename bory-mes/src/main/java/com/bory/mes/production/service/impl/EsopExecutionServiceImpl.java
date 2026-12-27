package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopStepView;
import com.bory.common.esop.port.SopVersionView;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.mes.production.domain.MesEsopEvidence;
import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopExecutionStep;
import com.bory.mes.production.domain.MesEsopExecutionStepDetail;
import com.bory.mes.production.domain.MesEsopMatch;
import com.bory.mes.production.domain.MesEsopMatchItem;
import com.bory.mes.production.domain.dto.EsopStepSubmitDTO;
import com.bory.mes.production.domain.vo.EsopExecutionProgressVO;
import com.bory.mes.production.mapper.MesEsopEvidenceMapper;
import com.bory.mes.production.mapper.MesEsopExecutionMapper;
import com.bory.mes.production.mapper.MesEsopExecutionStepDetailMapper;
import com.bory.mes.production.mapper.MesEsopExecutionStepMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemMapper;
import com.bory.mes.production.mapper.MesEsopMatchMapper;
import com.bory.mes.production.service.IEsopExecutionService;
import com.bory.mes.production.service.esop.EsopConstants;
import com.bory.mes.production.service.esop.EsopSnapshotService;

/**
 * ESOP 执行实现（§3.2.5/§3.2.6）。
 * <p>
 * 步骤集在开执行时从 SOP 版本快照冻结（port 取版本步骤视图 → 落 execution_step，
 * required_flag/snapshot_hash 同步冻结，V09 完成率分母取快照）。提交走"追加明细 + 主行最终裁决"
 * 双写（K01/D24）；进度轴 PENDING/IN_PROGRESS/SUBMITTED 与结果轴五值两轴不合并（FE-05/V01）。
 * 完成判定：完成率轴（已完必需步骤/必需步骤）与结果轴正交——安全关键未完成时即便 100% 完成
 * 也不得判完成（正交硬规则）；铁律四：全程绝不回写报工/产量。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class EsopExecutionServiceImpl implements IEsopExecutionService
{
    private final MesEsopMatchMapper matchMapper;
    private final MesEsopMatchItemMapper matchItemMapper;
    private final MesEsopExecutionMapper executionMapper;
    private final MesEsopExecutionStepMapper stepMapper;
    private final MesEsopExecutionStepDetailMapper detailMapper;
    private final MesEsopEvidenceMapper evidenceMapper;
    private final ObjectProvider<SopContentQueryPort> sopPortProvider;
    private final EsopSnapshotService snapshotService;

    public EsopExecutionServiceImpl(MesEsopMatchMapper matchMapper,
            MesEsopMatchItemMapper matchItemMapper,
            MesEsopExecutionMapper executionMapper,
            MesEsopExecutionStepMapper stepMapper,
            MesEsopExecutionStepDetailMapper detailMapper,
            MesEsopEvidenceMapper evidenceMapper,
            ObjectProvider<SopContentQueryPort> sopPortProvider,
            EsopSnapshotService snapshotService)
    {
        this.matchMapper = matchMapper;
        this.matchItemMapper = matchItemMapper;
        this.executionMapper = executionMapper;
        this.stepMapper = stepMapper;
        this.detailMapper = detailMapper;
        this.evidenceMapper = evidenceMapper;
        this.sopPortProvider = sopPortProvider;
        this.snapshotService = snapshotService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MesEsopExecution open(Long matchItemId, Long employeeId)
    {
        MesEsopMatchItem item = matchItemMapper.selectById(matchItemId);
        if (item == null)
        {
            throw new ServiceException("匹配候选不存在: " + matchItemId);
        }
        if (!EsopConstants.CANDIDATE_SELECTED.equals(item.getCandidateStatus())
                && !EsopConstants.CANDIDATE_VERSION_CONFLICT.equals(item.getCandidateStatus()))
        {
            // MISSING/REJECTED 不可开执行；安全必需缺失不得豁免（正交硬规则在解释层已提示）
            throw new ServiceException("候选状态 " + item.getCandidateStatus() + " 不可开始执行（MISSING/REJECTED 需先补版本或人工裁定）");
        }
        MesEsopExecution existing = executionMapper.selectOne(new LambdaQueryWrapper<MesEsopExecution>()
                .eq(MesEsopExecution::getMatchItemId, matchItemId)
                .eq(MesEsopExecution::getEmployeeId, employeeId)
                .last("limit 1"));
        if (existing != null)
        {
            return existing; // uk(match_item_id, employee_id) 幂等复用
        }
        MesEsopMatch match = matchMapper.selectById(item.getMatchId());
        if (match == null)
        {
            throw new ServiceException("匹配主记录不存在: " + item.getMatchId());
        }
        SopContentQueryPort port = sopPortProvider.getIfAvailable();
        SopVersionView version = port == null || item.getSopVersionId() == null
                ? null : port.findVersion(item.getSopVersionId());
        if (version == null || version.getSteps() == null || version.getSteps().isEmpty())
        {
            // fail-closed：无内容快照不开执行（安全类缺失不得放行）
            throw new ServiceException("SOP 版本内容快照不可用（端口未装配/版本悬空/步骤为空），无法建立执行");
        }
        MesEsopExecution execution = new MesEsopExecution();
        execution.setMatchItemId(matchItemId);
        execution.setEmployeeId(employeeId);
        execution.setReportId(match.getReportId());
        execution.setOperationSeq(match.getOperationSeq());
        execution.setSopId(item.getSopId());
        execution.setSopVersionId(item.getSopVersionId());
        execution.setWorkstationSiteId(match.getWorkstationSiteId());
        execution.setEquipmentCode(match.getEquipmentCode());
        execution.setMoldId(match.getMoldId());
        execution.setExecStatus(EsopConstants.EXEC_IN_PROGRESS);
        execution.setStartTime(LocalDateTime.now());
        execution.setCompletionRate(BigDecimal.ZERO);
        execution.setStepSnapshotHash(snapshotService.stepSnapshotHash(version.getSteps()));
        execution.setContextSource(match.getContextSource());
        executionMapper.insert(execution);

        for (SopStepView sv : version.getSteps())
        {
            MesEsopExecutionStep step = new MesEsopExecutionStep();
            step.setExecutionId(execution.getId());
            step.setSopStepId(sv.getStepId());
            step.setStepNo(sv.getStepNo());
            step.setProgressStatus(EsopConstants.STEP_PENDING);
            step.setParamCode(sv.getParamCode());
            step.setUnit(sv.getUnit());
            // 必需步骤=需确认/需证据/安全关键之一（完成率分母成员，随快照冻结 V09）
            step.setRequiredFlag(isRequired(sv) ? 1 : 0);
            step.setStepSnapshotHash(snapshotService.stepSnapshotHash(List.of(sv)));
            stepMapper.insert(step);
        }
        return execution;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MesEsopExecutionStep submitStep(EsopStepSubmitDTO submit)
    {
        if (submit == null || submit.getExecutionStepId() == null || isBlank(submit.getAction()))
        {
            throw new ServiceException("步骤提交参数不完整");
        }
        MesEsopExecutionStep step = stepMapper.selectById(submit.getExecutionStepId());
        if (step == null)
        {
            throw new ServiceException("执行步骤不存在: " + submit.getExecutionStepId());
        }
        MesEsopExecution execution = executionMapper.selectById(step.getExecutionId());
        if (execution == null)
        {
            throw new ServiceException("执行不存在: " + step.getExecutionId());
        }
        if (!EsopConstants.EXEC_IN_PROGRESS.equals(execution.getExecStatus()))
        {
            throw new ServiceException("执行状态 " + execution.getExecStatus() + " 不允许提交步骤");
        }
        SopStepView sv = findStepView(execution.getSopVersionId(), step.getSopStepId());

        if ("START".equals(submit.getAction()))
        {
            if (!EsopConstants.STEP_PENDING.equals(step.getProgressStatus()))
            {
                throw new ServiceException("步骤已提交，不能重复开始");
            }
            MesEsopExecutionStep upd = new MesEsopExecutionStep();
            upd.setId(step.getId());
            upd.setVersion(step.getVersion());
            upd.setProgressStatus(EsopConstants.STEP_IN_PROGRESS);
            upd.setStartTime(LocalDateTime.now());
            upd.setOperatorId(currentUserId());
            stepMapper.updateById(upd);
            step.setProgressStatus(EsopConstants.STEP_IN_PROGRESS);
            return step;
        }

        boolean safety = sv != null && intToBool(sv.getSafetyCriticalFlag());
        String result = submit.getResultStatus() == null ? "" : submit.getResultStatus().trim().toUpperCase();
        if ("SKIP".equals(result) || EsopConstants.RESULT_SKIPPED.equals(result)
                || "SKIP".equals(submit.getAction()))
        {
            if (safety)
            {
                throw new ServiceException("安全关键步骤不可跳过（正交硬规则）");
            }
            if (isBlank(submit.getSkipReason()))
            {
                throw new ServiceException("跳过步骤必须填写理由");
            }
            result = EsopConstants.RESULT_SKIPPED;
        }
        else
        {
            if (sv != null && intToBool(sv.getConfirmRequired()) && !Boolean.TRUE.equals(submit.getConfirmFlag()))
            {
                if (isBlank(submit.getWarnAckReason()))
                {
                    throw new ServiceException("该步骤需确认后提交；带警告放行必须填确认理由（WARN_ACK）");
                }
                result = EsopConstants.RESULT_WARN_ACK;
            }
            if (!List.of(EsopConstants.RESULT_PASS, EsopConstants.RESULT_PARTIAL, EsopConstants.RESULT_FAIL,
                    EsopConstants.RESULT_WARN_ACK).contains(result))
            {
                throw new ServiceException("非法提交结果: " + submit.getResultStatus());
            }
        }

        // 参数闭区间服务端终判（L≤x≤U，生效区间的左闭右开是另一套语义 FE-G41/D21）
        String paramCheck = null;
        BigDecimal measured = submit.measuredAsDecimal();
        if (sv != null && sv.getLowerLimit() != null || sv != null && sv.getUpperLimit() != null)
        {
            if (measured == null)
            {
                throw new ServiceException("该步骤有参数上下限，measured_value 必填且须为数值");
            }
            boolean pass = (sv.getLowerLimit() == null || measured.compareTo(sv.getLowerLimit()) >= 0)
                    && (sv.getUpperLimit() == null || measured.compareTo(sv.getUpperLimit()) <= 0);
            paramCheck = pass ? EsopConstants.CHECK_PASS : EsopConstants.CHECK_FAIL;
            if (!pass && EsopConstants.RESULT_PASS.equals(result))
            {
                throw new ServiceException("参数超出界限（判定 " + paramCheck + "），结果轴不允许 PASS");
            }
        }
        else if (EsopConstants.RESULT_PASS.equals(result) && measured == null
                && sv != null && !isBlank(sv.getParamCode()))
        {
            // 有参数编码但无界限：只记录实测不再终判
            paramCheck = EsopConstants.CHECK_PASS;
        }

        int submissionNo = Math.toIntExact(detailMapper.selectCount(new LambdaQueryWrapper<MesEsopExecutionStepDetail>()
                .eq(MesEsopExecutionStepDetail::getExecutionStepId, step.getId()))) + 1;
        MesEsopExecutionStepDetail detail = new MesEsopExecutionStepDetail();
        detail.setExecutionStepId(step.getId());
        detail.setSubmissionNo(submissionNo);
        detail.setMeasuredValue(submit.getMeasuredValue());
        detail.setUnit(step.getUnit());
        detail.setParamCheckResult(paramCheck);
        detail.setResultStatus(result);
        detail.setOperatorId(currentUserId());
        detail.setSubmittedAt(submit.getSubmittedAt() != null ? submit.getSubmittedAt() : LocalDateTime.now());
        detail.setEvidenceId(submit.getEvidenceId());
        detailMapper.insert(detail);

        MesEsopExecutionStep upd = new MesEsopExecutionStep();
        upd.setId(step.getId());
        upd.setVersion(step.getVersion());
        upd.setProgressStatus(EsopConstants.STEP_SUBMITTED);
        upd.setResultStatus(result);
        upd.setParamCheckResult(paramCheck);
        upd.setMeasuredValue(submit.getMeasuredValue());
        if (EsopConstants.RESULT_SKIPPED.equals(result))
        {
            upd.setSkipReason(submit.getSkipReason());
        }
        if (EsopConstants.RESULT_WARN_ACK.equals(result))
        {
            upd.setWarnAckBy(currentUserId());
            upd.setWarnAckTime(LocalDateTime.now());
            upd.setWarnAckReason(submit.getWarnAckReason());
        }
        upd.setOperatorId(currentUserId());
        upd.setFinishTime(LocalDateTime.now());
        stepMapper.updateById(upd);
        return stepMapper.selectById(step.getId());
    }

    @Override
    public EsopExecutionProgressVO progress(Long executionId)
    {
        MesEsopExecution execution = requireExecution(executionId);
        List<MesEsopExecutionStep> steps = listSteps(executionId);
        EsopExecutionProgressVO vo = new EsopExecutionProgressVO();
        vo.setExecutionId(executionId);
        vo.setExecStatus(execution.getExecStatus());
        vo.setSopId(execution.getSopId());
        vo.setSopVersionId(execution.getSopVersionId());
        vo.setExecution(execution);
        vo.setSteps(steps);
        vo.setStepTotal(steps.size());
        vo.setStepDone((int) steps.stream().filter(this::isDone).count());
        int reqTotal = 0;
        int reqDone = 0;
        int safetyPending = 0;
        int evidencePending = 0;
        SopContentQueryPort port = sopPortProvider.getIfAvailable();
        SopVersionView version = port == null || execution.getSopVersionId() == null
                ? null : port.findVersion(execution.getSopVersionId());
        for (MesEsopExecutionStep s : steps)
        {
            boolean required = intToBool(s.getRequiredFlag());
            if (required)
            {
                reqTotal++;
                if (isDone(s))
                {
                    reqDone++;
                }
            }
            SopStepView sv = version == null ? null : findStep(version, s.getSopStepId());
            boolean safety = sv != null && intToBool(sv.getSafetyCriticalFlag());
            if (safety && !safetyResolvedOk(s))
            {
                safetyPending++;
            }
            if (required && sv != null && intToBool(sv.getEvidenceRequired()) && !boundEvidence(executionId, s.getId()))
            {
                evidencePending++;
            }
        }
        BigDecimal rate = reqTotal == 0 ? new BigDecimal("100.00")
                : BigDecimal.valueOf(reqDone).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(reqTotal), 2, RoundingMode.HALF_UP);
        vo.setRequiredStepTotal(reqTotal);
        vo.setRequiredStepDone(reqDone);
        vo.setCompletionRate(rate);
        vo.setSafetyPendingCount(safetyPending);
        vo.setEvidencePendingCount(evidencePending);
        boolean canFinish = reqDone == reqTotal && safetyPending == 0 && evidencePending == 0;
        vo.setCanFinish(canFinish);
        if (!canFinish)
        {
            StringBuilder reason = new StringBuilder();
            if (reqDone < reqTotal)
            {
                reason.append("必需步骤未完成 ").append(reqDone).append('/').append(reqTotal).append("；");
            }
            if (safetyPending > 0)
            {
                reason.append("安全关键步骤未完成 ").append(safetyPending).append(" 项（完成率 100% 亦不得判完成）；");
            }
            if (evidencePending > 0)
            {
                reason.append("必需证据未闭环 ").append(evidencePending).append(" 项；");
            }
            if (version == null && !steps.isEmpty())
            {
                reason.append("SOP 版本快照不可用，安全/证据按未闭环处理（fail-closed）；");
            }
            vo.setBlockedReason(reason.toString());
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MesEsopExecution finish(Long executionId)
    {
        MesEsopExecution execution = requireExecution(executionId);
        if (EsopConstants.EXEC_COMPLETED.equals(execution.getExecStatus()))
        {
            return execution;
        }
        EsopExecutionProgressVO progress = progress(executionId);
        if (!Boolean.TRUE.equals(progress.getCanFinish()))
        {
            throw new ServiceException("不满足完成条件：" + progress.getBlockedReason());
        }
        MesEsopExecution upd = new MesEsopExecution();
        upd.setId(executionId);
        upd.setVersion(execution.getVersion());
        upd.setExecStatus(EsopConstants.EXEC_COMPLETED);
        upd.setCompleteTime(LocalDateTime.now());
        upd.setCompletionRate(progress.getCompletionRate());
        executionMapper.updateById(upd);
        return executionMapper.selectById(executionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int suspend(Long executionId, String reason)
    {
        MesEsopExecution execution = requireExecution(executionId);
        if (!EsopConstants.EXEC_IN_PROGRESS.equals(execution.getExecStatus()))
        {
            throw new ServiceException("仅进行中执行可挂起（当前 " + execution.getExecStatus() + "）");
        }
        MesEsopExecution upd = new MesEsopExecution();
        upd.setId(executionId);
        upd.setVersion(execution.getVersion());
        upd.setExecStatus(EsopConstants.EXEC_SUSPENDED);
        upd.setRemark(reason);
        return executionMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int resume(Long executionId)
    {
        MesEsopExecution execution = requireExecution(executionId);
        if (!EsopConstants.EXEC_SUSPENDED.equals(execution.getExecStatus()))
        {
            throw new ServiceException("仅挂起执行可恢复（当前 " + execution.getExecStatus() + "）");
        }
        MesEsopExecution upd = new MesEsopExecution();
        upd.setId(executionId);
        upd.setVersion(execution.getVersion());
        upd.setExecStatus(EsopConstants.EXEC_IN_PROGRESS);
        return executionMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int abort(Long executionId, String reason)
    {
        MesEsopExecution execution = requireExecution(executionId);
        if (EsopConstants.EXEC_COMPLETED.equals(execution.getExecStatus())
                || EsopConstants.EXEC_ABORTED.equals(execution.getExecStatus()))
        {
            throw new ServiceException("已完成/已终止执行不可再终止");
        }
        MesEsopExecution upd = new MesEsopExecution();
        upd.setId(executionId);
        upd.setVersion(execution.getVersion());
        upd.setExecStatus(EsopConstants.EXEC_ABORTED);
        upd.setRemark(reason);
        return executionMapper.updateById(upd);
    }

    @Override
    public List<MesEsopExecutionStep> listSteps(Long executionId)
    {
        return stepMapper.selectList(new LambdaQueryWrapper<MesEsopExecutionStep>()
                .eq(MesEsopExecutionStep::getExecutionId, executionId)
                .orderByAsc(MesEsopExecutionStep::getStepNo)
                .orderByAsc(MesEsopExecutionStep::getId));
    }

    @Override
    public List<MesEsopExecutionStepDetail> listStepSubmits(Long executionId, Long executionStepId)
    {
        MesEsopExecutionStep step = executionStepId == null ? null : stepMapper.selectById(executionStepId);
        if (step == null)
        {
            throw new ServiceException("执行步骤不存在: " + executionStepId);
        }
        if (executionId == null || !executionId.equals(step.getExecutionId()))
        {
            throw new ServiceException("步骤 " + executionStepId + " 不属于执行 " + executionId);
        }
        return detailMapper.selectList(new LambdaQueryWrapper<MesEsopExecutionStepDetail>()
                .eq(MesEsopExecutionStepDetail::getExecutionStepId, executionStepId)
                .orderByAsc(MesEsopExecutionStepDetail::getSubmittedAt)
                .orderByAsc(MesEsopExecutionStepDetail::getSubmissionNo));
    }

    @Override
    public com.baomidou.mybatisplus.core.metadata.IPage<MesEsopExecution> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopExecution> page, MesEsopExecution query)
    {
        LambdaQueryWrapper<MesEsopExecution> w = new LambdaQueryWrapper<>();
        if (query != null)
        {
            w.eq(query.getMatchItemId() != null, MesEsopExecution::getMatchItemId, query.getMatchItemId());
            w.eq(query.getReportId() != null, MesEsopExecution::getReportId, query.getReportId());
            w.eq(query.getEmployeeId() != null, MesEsopExecution::getEmployeeId, query.getEmployeeId());
            w.eq(query.getSopId() != null, MesEsopExecution::getSopId, query.getSopId());
            w.eq(!isBlank(query.getExecStatus()), MesEsopExecution::getExecStatus, query.getExecStatus());
        }
        w.orderByDesc(MesEsopExecution::getId);
        return executionMapper.selectPage(page, w);
    }

    @Override
    public MesEsopExecution selectById(Long id)
    {
        return executionMapper.selectById(id);
    }

    // ------------------------------------------------------------------

    /** 完成（进度轴口径）：SUBMITTED 即已处置（结果轴另看） */
    private boolean isDone(MesEsopExecutionStep s)
    {
        return EsopConstants.STEP_SUBMITTED.equals(s.getProgressStatus());
    }

    /** 安全关键步骤"已解决"：完成且结果 PASS/PARTIAL/WARN_ACK（SKIPPED/FAIL 不算） */
    private boolean safetyResolvedOk(MesEsopExecutionStep s)
    {
        if (!isDone(s))
        {
            return false;
        }
        String r = s.getResultStatus();
        return EsopConstants.RESULT_PASS.equals(r) || EsopConstants.RESULT_PARTIAL.equals(r)
                || EsopConstants.RESULT_WARN_ACK.equals(r);
    }

    private boolean boundEvidence(Long executionId, Long stepId)
    {
        return evidenceMapper.selectCount(new LambdaQueryWrapper<MesEsopEvidence>()
                .eq(MesEsopEvidence::getExecutionId, executionId)
                .eq(MesEsopEvidence::getExecutionStepId, stepId)
                .eq(MesEsopEvidence::getBindStatus, EsopConstants.EVIDENCE_BIND_BOUND)
                .eq(MesEsopEvidence::getVoidedFlag, 0)) > 0;
    }

    private static boolean isRequired(SopStepView sv)
    {
        return intToBool(sv.getConfirmRequired()) || intToBool(sv.getEvidenceRequired())
                || intToBool(sv.getSafetyCriticalFlag());
    }

    private SopStepView findStepView(Long sopVersionId, Long sopStepId)
    {
        SopContentQueryPort port = sopPortProvider.getIfAvailable();
        if (port == null || sopVersionId == null)
        {
            return null;
        }
        SopVersionView version = port.findVersion(sopVersionId);
        return version == null ? null : findStep(version, sopStepId);
    }

    private static SopStepView findStep(SopVersionView version, Long sopStepId)
    {
        if (version.getSteps() == null || sopStepId == null)
        {
            return null;
        }
        for (SopStepView sv : version.getSteps())
        {
            if (sopStepId.equals(sv.getStepId()))
            {
                return sv;
            }
        }
        return null;
    }

    private MesEsopExecution requireExecution(Long executionId)
    {
        MesEsopExecution execution = executionId == null ? null : executionMapper.selectById(executionId);
        if (execution == null)
        {
            throw new ServiceException("执行不存在: " + executionId);
        }
        return execution;
    }

    private static Long currentUserId()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (RuntimeException e)
        {
            return null;
        }
    }

    private static boolean intToBool(Integer v)
    {
        return v != null && v != 0;
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
