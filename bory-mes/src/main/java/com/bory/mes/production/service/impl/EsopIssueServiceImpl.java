package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopMasterSummary;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopExecutionStep;
import com.bory.mes.production.domain.MesEsopIssue;
import com.bory.mes.production.domain.dto.EsopIssueDTO;
import com.bory.mes.production.domain.vo.EsopIssueHistoryVO;
import com.bory.mes.production.domain.vo.EsopResumeCheckVO;
import com.bory.mes.production.mapper.MesEsopExecutionMapper;
import com.bory.mes.production.mapper.MesEsopExecutionStepMapper;
import com.bory.mes.production.mapper.MesEsopIssueMapper;
import com.bory.mes.production.service.IEsopIssueService;
import com.bory.mes.production.service.esop.EsopConstants;
import com.bory.system.number.service.BusinessNumberService;

/**
 * ESOP 异常实现（§3.2.9 U01 两层结构：主状态四态 OPEN/ACKED/FIXING/CLOSED + 子状态细化）。
 * <p>
 * 状态机（自裁采用值，规格只锁主状态）：
 * register→OPEN/REPORTED；assign→OPEN/ASSIGNED（改派记 reassign 三字段）；
 * process→ACKED→FIXING/PROCESSING（rootCause+actionTaken 必填）；
 * review→复核人≠处理人（硬规则）；驳回回 FIXING/PROCESSING，通过置子态 RESOLVED；
 * close→CLOSED/（closed 三字段）：decision=FIXED 缺省，fixed_version_id 硬前置且须复核通过（U03）；
 * decision=REJECTED 无效关闭（U02 九态），免版本但理由必填并落 remark 留痕；
 * reopen→OPEN/REPORTED，reopen_count+1。
 * 同源判重 uk(execution_step_id, issue_type, open_flag)：同步骤同类型仅一条活行。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class EsopIssueServiceImpl implements IEsopIssueService
{
    private static final Set<String> TYPES = Set.of(EsopConstants.ISSUE_TYPE_CONTENT_ERROR,
            EsopConstants.ISSUE_TYPE_NOT_MATCH_REALITY, EsopConstants.ISSUE_TYPE_MISSING_STEP,
            EsopConstants.ISSUE_TYPE_UNCLEAR);
    private static final Set<String> SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> BLOCKING = Set.of("L1", "L2");

    /** 关闭决策变体（U02/FE-G55：REJECTED=无效关闭走同一 close 命令，免 fixedVersionId） */
    private static final String CLOSE_FIXED = "FIXED";
    private static final String CLOSE_REJECTED = "REJECTED";

    private final MesEsopIssueMapper issueMapper;
    private final MesEsopExecutionStepMapper stepMapper;
    private final MesEsopExecutionMapper executionMapper;
    private final BusinessNumberService businessNumberService;
    private final ObjectProvider<SopContentQueryPort> sopPortProvider;

    public EsopIssueServiceImpl(MesEsopIssueMapper issueMapper,
            MesEsopExecutionStepMapper stepMapper,
            MesEsopExecutionMapper executionMapper,
            BusinessNumberService businessNumberService,
            ObjectProvider<SopContentQueryPort> sopPortProvider)
    {
        this.issueMapper = issueMapper;
        this.stepMapper = stepMapper;
        this.executionMapper = executionMapper;
        this.businessNumberService = businessNumberService;
        this.sopPortProvider = sopPortProvider;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long register(EsopIssueDTO dto)
    {
        if (dto == null || !TYPES.contains(dto.getIssueType()))
        {
            throw new ServiceException("异常类型必须为四值之一（CONTENT_ERROR/NOT_MATCH_REALITY/MISSING_STEP/UNCLEAR）");
        }
        if (isBlank(dto.getIssueDesc()))
        {
            throw new ServiceException("异常描述必填");
        }
        if (dto.getSopId() == null && dto.getExecutionStepId() == null)
        {
            throw new ServiceException("异常须挂 SOP 或执行步骤（两层结构采集字段）");
        }
        if (dto.getExecutionStepId() != null)
        {
            MesEsopIssue open = issueMapper.selectOne(new LambdaQueryWrapper<MesEsopIssue>()
                    .eq(MesEsopIssue::getExecutionStepId, dto.getExecutionStepId())
                    .eq(MesEsopIssue::getIssueType, dto.getIssueType())
                    .ne(MesEsopIssue::getIssueStatus, EsopConstants.ISSUE_CLOSED)
                    .last("limit 1"));
            if (open != null)
            {
                throw new ServiceException("同源未关闭异常已存在: " + open.getIssueNo());
            }
        }
        MesEsopIssue issue = new MesEsopIssue();
        issue.setIssueNo(businessNumberService.generate(EsopConstants.NUMBER_RULE_ISSUE, java.util.Map.of()));
        issue.setIssueType(dto.getIssueType());
        issue.setIssueStatus(EsopConstants.ISSUE_OPEN);
        issue.setSubStatus("REPORTED");
        // FE-06 §二：SOP 缺陷四值 issue_type 默认严重程度均为「高」（U08 仅默认，不推导权限/阻断）
        issue.setSeverity("HIGH");
        issue.setSopId(dto.getSopId());
        issue.setSopVersionId(dto.getSopVersionId());
        issue.setReportId(dto.getReportId());
        issue.setOperationSeq(dto.getOperationSeq());
        issue.setExecutionStepId(dto.getExecutionStepId());
        if (dto.getBlockingLevel() != null && !BLOCKING.contains(dto.getBlockingLevel()))
        {
            throw new ServiceException("一期阻断层级仅支持 L1/L2（L3/L4 无载体 FE-G49/D27）");
        }
        issue.setBlockingLevel(dto.getBlockingLevel());
        issue.setIssueDesc(dto.getIssueDesc());
        issue.setReporterId(currentUserId());
        issue.setReopenCount(0);
        issueMapper.insert(issue);
        return issue.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int assign(EsopIssueDTO dto)
    {
        MesEsopIssue issue = require(dto == null ? null : dto.getIssueId());
        if (EsopConstants.ISSUE_CLOSED.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("已关闭异常不可指派（请重开）");
        }
        if (dto.getHandlerUserId() == null)
        {
            throw new ServiceException("处理人必填");
        }
        boolean reassign = issue.getHandlerUserId() != null;
        if (reassign && isBlank(dto.getReassignReason()))
        {
            throw new ServiceException("改派必须填写理由");
        }
        MesEsopIssue upd = new MesEsopIssue();
        upd.setId(issue.getId());
        upd.setVersion(issue.getVersion());
        upd.setHandlerUserId(dto.getHandlerUserId());
        upd.setSubStatus("ASSIGNED");
        if (reassign)
        {
            upd.setReassignReason(dto.getReassignReason());
            upd.setReassignBy(currentUserId());
            upd.setReassignTime(LocalDateTime.now());
        }
        return issueMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int process(EsopIssueDTO dto)
    {
        MesEsopIssue issue = require(dto == null ? null : dto.getIssueId());
        if (EsopConstants.ISSUE_CLOSED.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("已关闭异常不可处理（请重开）");
        }
        if (isBlank(dto.getRootCause()) || isBlank(dto.getActionTaken()))
        {
            throw new ServiceException("处理须同时提交根因与处置措施");
        }
        MesEsopIssue upd = new MesEsopIssue();
        upd.setId(issue.getId());
        upd.setVersion(issue.getVersion());
        upd.setIssueStatus(EsopConstants.ISSUE_FIXING);
        upd.setSubStatus("PROCESSING");
        upd.setRootCause(dto.getRootCause());
        upd.setActionTaken(dto.getActionTaken());
        upd.setHandledBy(currentUserId());
        upd.setHandledTime(LocalDateTime.now());
        return issueMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int review(EsopIssueDTO dto)
    {
        MesEsopIssue issue = require(dto == null ? null : dto.getIssueId());
        if (!EsopConstants.ISSUE_FIXING.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("仅处理中(FIXING)异常可复核（当前 " + issue.getIssueStatus() + "）");
        }
        Long reviewer = currentUserId();
        if (issue.getHandledBy() != null && issue.getHandledBy().equals(reviewer))
        {
            throw new ServiceException("处理人不得复核自己的处理结果（复核分权硬规则）");
        }
        boolean pass = dto.getReviewComment() == null || !dto.getReviewComment().startsWith("REJECT");
        MesEsopIssue upd = new MesEsopIssue();
        upd.setId(issue.getId());
        upd.setVersion(issue.getVersion());
        upd.setReviewerId(reviewer);
        upd.setReviewTime(LocalDateTime.now());
        upd.setReviewComment(dto.getReviewComment());
        upd.setSubStatus(pass ? "RESOLVED" : "PROCESSING");
        return issueMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int close(EsopIssueDTO dto)
    {
        MesEsopIssue issue = require(dto == null ? null : dto.getIssueId());
        if (EsopConstants.ISSUE_CLOSED.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("异常已关闭");
        }
        String decision = isBlank(dto.getCloseDecision()) ? CLOSE_FIXED
                : dto.getCloseDecision().trim().toUpperCase();
        if (!CLOSE_FIXED.equals(decision) && !CLOSE_REJECTED.equals(decision))
        {
            throw new ServiceException("关闭决策仅支持 FIXED（挂整改版本）/ REJECTED（无效关闭）");
        }
        MesEsopIssue upd = new MesEsopIssue();
        upd.setId(issue.getId());
        upd.setVersion(issue.getVersion());
        upd.setIssueStatus(EsopConstants.ISSUE_CLOSED);
        upd.setClosedBy(currentUserId());
        upd.setClosedTime(LocalDateTime.now());
        if (CLOSE_REJECTED.equals(decision))
        {
            // 无效关闭（U02 九态之 REJECTED→主态 CLOSED）：判定异常无效、免 fixedVersionId，
            // 但必须留理由（FE-T 矩阵⑤审计口径）；安全类一律禁 REJECTED 路径由专表四值类型天然排除（U01 引用制）。
            if (isBlank(dto.getCloseReason()))
            {
                throw new ServiceException("无效关闭（REJECTED）必须填写理由");
            }
            upd.setSubStatus(CLOSE_REJECTED);
            upd.setRemark("无效关闭（REJECTED）：" + dto.getCloseReason());
            return issueMapper.updateById(upd);
        }
        if (dto.getFixedVersionId() == null)
        {
            throw new ServiceException("关闭硬前置：必须指定修复后的 SOP 版本 fixed_version_id");
        }
        if (!"RESOLVED".equals(issue.getSubStatus()))
        {
            throw new ServiceException("关闭前置：复核须已通过（子态 RESOLVED，当前 " + issue.getSubStatus() + "）");
        }
        upd.setSubStatus("CLOSED");
        upd.setFixedVersionId(dto.getFixedVersionId());
        return issueMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reopen(EsopIssueDTO dto)
    {
        MesEsopIssue issue = require(dto == null ? null : dto.getIssueId());
        if (!EsopConstants.ISSUE_CLOSED.equals(issue.getIssueStatus()))
        {
            throw new ServiceException("仅已关闭异常可重开（当前 " + issue.getIssueStatus() + "）");
        }
        if (isBlank(dto.getReopenReason()))
        {
            throw new ServiceException("重开必须填写理由");
        }
        // 重开=活行键让位后再新活行（uk step+type+open_flag 在 CLOSED 时生成列为 NULL 放行）
        MesEsopIssue upd = new MesEsopIssue();
        upd.setId(issue.getId());
        upd.setVersion(issue.getVersion());
        upd.setIssueStatus(EsopConstants.ISSUE_OPEN);
        upd.setSubStatus("REPORTED");
        upd.setReopenCount((issue.getReopenCount() == null ? 0 : issue.getReopenCount()) + 1);
        upd.setRemark("重开：" + dto.getReopenReason());
        return issueMapper.updateById(upd);
    }

    @Override
    public com.baomidou.mybatisplus.core.metadata.IPage<MesEsopIssue> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopIssue> page, MesEsopIssue query)
    {
        LambdaQueryWrapper<MesEsopIssue> w = new LambdaQueryWrapper<>();
        if (query != null)
        {
            w.eq(!isBlank(query.getIssueType()), MesEsopIssue::getIssueType, query.getIssueType());
            w.eq(!isBlank(query.getIssueStatus()), MesEsopIssue::getIssueStatus, query.getIssueStatus());
            w.eq(query.getSopId() != null, MesEsopIssue::getSopId, query.getSopId());
            w.eq(query.getReportId() != null, MesEsopIssue::getReportId, query.getReportId());
            w.eq(query.getHandlerUserId() != null, MesEsopIssue::getHandlerUserId, query.getHandlerUserId());
            w.eq(query.getExecutionStepId() != null, MesEsopIssue::getExecutionStepId, query.getExecutionStepId());
        }
        w.orderByDesc(MesEsopIssue::getId);
        return issueMapper.selectPage(page, w);
    }

    @Override
    public MesEsopIssue selectById(Long id)
    {
        MesEsopIssue issue = issueMapper.selectById(id);
        if (issue != null && issue.getSopId() != null)
        {
            // ownerUserId 跨域只读回填（U04 默认处理人来源 sop_master.owner_user_id）：
            // 端口缺席/主档悬空保持 null（悬空引用不阻断，与 MISSING 候选语义一致）
            SopContentQueryPort port = sopPortProvider.getIfAvailable();
            if (port != null)
            {
                SopMasterSummary master = port.findMaster(issue.getSopId());
                if (master != null)
                {
                    issue.setOwnerUserId(master.getOwnerUserId());
                }
            }
        }
        return issue;
    }

    @Override
    public List<EsopIssueHistoryVO> history(Long issueId)
    {
        MesEsopIssue issue = require(issueId);
        List<EsopIssueHistoryVO> nodes = new ArrayList<>();
        nodes.add(node("REPORTED", "登记上报", true, toLocal(issue.getGmtCreate()), issue.getReporterId(),
                issue.getIssueDesc()));
        if (issue.getHandlerUserId() != null)
        {
            nodes.add(node("ASSIGNED", "指派处理人", true, null, null,
                    "处理人 " + issue.getHandlerUserId() + "；首次指派操作人/时刻无留痕载体（FE-G47），以改派记录为准"));
        }
        if (issue.getReassignTime() != null)
        {
            nodes.add(node("REASSIGNED", "改派", true, issue.getReassignTime(), issue.getReassignBy(),
                    issue.getReassignReason()));
        }
        if (issue.getHandledTime() != null || !isBlank(issue.getRootCause()) || !isBlank(issue.getActionTaken()))
        {
            nodes.add(node("PROCESSING", "处理", issue.getHandledTime() != null, issue.getHandledTime(),
                    issue.getHandledBy(), "根因：" + nz(issue.getRootCause()) + "；措施：" + nz(issue.getActionTaken())));
        }
        if (issue.getReviewTime() != null)
        {
            boolean rejected = issue.getReviewComment() != null && issue.getReviewComment().startsWith("REJECT");
            nodes.add(node("REVIEW", rejected ? "复核驳回" : "复核通过", true, issue.getReviewTime(),
                    issue.getReviewerId(), issue.getReviewComment()));
        }
        if (issue.getClosedTime() != null)
        {
            boolean invalid = CLOSE_REJECTED.equals(issue.getSubStatus());
            nodes.add(node("CLOSE", invalid ? "无效关闭（REJECTED）" : "关闭（挂整改版本）", true,
                    issue.getClosedTime(), issue.getClosedBy(),
                    invalid ? nz(issue.getRemark()) : "fixedVersionId=" + issue.getFixedVersionId()));
        }
        if (issue.getReopenCount() != null && issue.getReopenCount() > 0)
        {
            nodes.add(node("REOPEN", "重开（共 " + issue.getReopenCount() + " 次）", true, null, null,
                    "重开时刻/操作人无独立载体（FE-G47 多轮历史），最新理由见备注"));
        }
        return nodes;
    }

    @Override
    public EsopResumeCheckVO resumeCheck(Long issueId)
    {
        MesEsopIssue issue = require(issueId);
        EsopResumeCheckVO vo = new EsopResumeCheckVO();
        vo.setIssueId(issue.getId());
        vo.setIssueStatus(issue.getIssueStatus());
        vo.setSubStatus(issue.getSubStatus());

        // 关联执行现状（issue→step→execution，只读；无步骤关联时 execStatus 保持 null）
        MesEsopExecution execution = null;
        if (issue.getExecutionStepId() != null)
        {
            MesEsopExecutionStep step = stepMapper.selectById(issue.getExecutionStepId());
            if (step != null && step.getExecutionId() != null)
            {
                execution = executionMapper.selectById(step.getExecutionId());
            }
        }
        vo.setExecStatus(execution == null ? null : execution.getExecStatus());

        List<EsopResumeCheckVO.Item> items = new ArrayList<>();
        // 1) ProfessionalApproved：复核通过事实可从留痕字段判定
        boolean rejectedReview = issue.getReviewComment() != null && issue.getReviewComment().startsWith("REJECT");
        boolean approved = issue.getReviewerId() != null && !rejectedReview
                && ("RESOLVED".equals(issue.getSubStatus()) || "PENDING_RESUME".equals(issue.getSubStatus()));
        items.add(new EsopResumeCheckVO.Item("professionalApproved", approved,
                rejectedReview ? "复核被驳回（REJECT 前缀），回处理中"
                        : approved ? "复核人 " + issue.getReviewerId() + " 已通过（子态 " + issue.getSubStatus() + "）"
                                : "尚无专业复核通过记录（reviewerId/子态未达 RESOLVED）"));
        // 2) RequiredEvidenceComplete：处置留痕可判缺项；完成度上限判定无证据引用载体（FE-G47/G63）
        boolean processed = !isBlank(issue.getRootCause()) && !isBlank(issue.getActionTaken());
        items.add(new EsopResumeCheckVO.Item("requiredEvidenceComplete", processed ? null : false,
                processed ? "根因与措施已留痕；必需处理证据的 DMS 引用无表列载体（FE-G47/G63），完成度以处置记录+专业单据为准，服务端不判定"
                        : "根因/处置措施未提交完整（不能只改状态）"));
        // 3) BlockingConditionsCleared：无阻断行可判真；L1/L2 解除状态与 L3/L4 跨域门禁无查询载体（FE-G49）
        if (isBlank(issue.getBlockingLevel()))
        {
            items.add(new EsopResumeCheckVO.Item("blockingConditionsCleared", true, "本单未设阻断，无待解除项"));
        }
        else
        {
            boolean l3l4 = !"L1".equals(issue.getBlockingLevel()) && !"L2".equals(issue.getBlockingLevel());
            items.add(new EsopResumeCheckVO.Item("blockingConditionsCleared", null,
                    issue.getBlockingLevel() + " 阻断解除状态无查询载体（"
                            + (l3l4 ? "L3/L4 跨域阻断模型待裁 FE-G49" : "解除依赖 resume 权限操作留痕，无结构化解除态") + "）"));
        }
        // 4) ContextRevalidated：重校验结论无回传载体（U11/FE-T54，FE-G49 恢复确认记录无表）
        items.add(new EsopResumeCheckVO.Item("contextRevalidated", null,
                (execution == null ? "无关联执行" : "关联执行当前状态 " + execution.getExecStatus())
                        + "；订单/工序/设备/模具/工位重新校验结果无回传载体（恢复确认记录无表 FE-G49）"));
        vo.setItems(items);

        boolean anyFail = items.stream().anyMatch(i -> Boolean.FALSE.equals(i.getPass()));
        boolean allPass = items.stream().allMatch(i -> Boolean.TRUE.equals(i.getPass()));
        // 三值汇总（Boolean 常量避免条件表达式自动拆箱 NPE）
        vo.setCanResume(anyFail ? Boolean.FALSE : allPass ? Boolean.TRUE : null);
        return vo;
    }

    private MesEsopIssue require(Long id)
    {
        MesEsopIssue issue = id == null ? null : issueMapper.selectById(id);
        if (issue == null)
        {
            throw new ServiceException("异常单不存在: " + id);
        }
        return issue;
    }

    private static EsopIssueHistoryVO node(String code, String name, boolean done, LocalDateTime time,
            Long operatorId, String note)
    {
        EsopIssueHistoryVO vo = new EsopIssueHistoryVO();
        vo.setNode(code);
        vo.setNodeName(name);
        vo.setDone(done);
        vo.setTime(time);
        vo.setOperatorId(operatorId);
        vo.setNote(note);
        return vo;
    }

    private static LocalDateTime toLocal(java.util.Date date)
    {
        return date == null ? null
                : LocalDateTime.ofInstant(date.toInstant(), java.time.ZoneId.systemDefault());
    }

    private static String nz(String value)
    {
        return value == null ? "" : value;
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

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
