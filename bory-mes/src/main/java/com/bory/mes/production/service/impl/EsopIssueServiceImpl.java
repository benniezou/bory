package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.mes.production.domain.MesEsopIssue;
import com.bory.mes.production.domain.dto.EsopIssueDTO;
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
 * close→CLOSED/（closed 三字段），fixed_version_id 硬前置且须复核通过；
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

    private final MesEsopIssueMapper issueMapper;
    private final BusinessNumberService businessNumberService;

    public EsopIssueServiceImpl(MesEsopIssueMapper issueMapper, BusinessNumberService businessNumberService)
    {
        this.issueMapper = issueMapper;
        this.businessNumberService = businessNumberService;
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
        issue.setSeverity("MEDIUM");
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
        if (dto.getFixedVersionId() == null)
        {
            throw new ServiceException("关闭硬前置：必须指定修复后的 SOP 版本 fixed_version_id");
        }
        if (!"RESOLVED".equals(issue.getSubStatus()))
        {
            throw new ServiceException("关闭前置：复核须已通过（子态 RESOLVED，当前 " + issue.getSubStatus() + "）");
        }
        MesEsopIssue upd = new MesEsopIssue();
        upd.setId(issue.getId());
        upd.setVersion(issue.getVersion());
        upd.setIssueStatus(EsopConstants.ISSUE_CLOSED);
        upd.setSubStatus("CLOSED");
        upd.setFixedVersionId(dto.getFixedVersionId());
        upd.setClosedBy(currentUserId());
        upd.setClosedTime(LocalDateTime.now());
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
        return issueMapper.selectById(id);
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
