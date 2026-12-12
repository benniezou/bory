package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectIssue;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmIssueSaveDTO;
import com.bory.pm.domain.dto.PmIssueStatusDTO;
import com.bory.pm.mapper.PmProjectIssueMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.service.IPmProjectIssueService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDictTypeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目问题风险服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmProjectIssueServiceImpl implements IPmProjectIssueService
{
    /** 字典：问题类型 */
    private static final String DICT_ISSUE_TYPE = "erp_pm_issue_type";
    /** 字典：问题状态 */
    private static final String DICT_ISSUE_STATUS = "erp_pm_issue_status";
    /** 字典：问题严重程度 */
    private static final String DICT_ISSUE_SEVERITY = "erp_pm_issue_severity";

    /**
     * 问题状态机（与字典 erp_pm_issue_status 种子值一致）：
     * OPEN→IN_PROGRESS→RESOLVED→CLOSED，OPEN/IN_PROGRESS→CANCELLED，CLOSED/CANCELLED 为终态。
     */
    private static final Map<String, Set<String>> ISSUE_TRANSITIONS = Map.of(
            PmConstants.ISSUE_OPEN, Set.of(PmConstants.ISSUE_IN_PROGRESS, PmConstants.ISSUE_CANCELLED),
            PmConstants.ISSUE_IN_PROGRESS, Set.of(PmConstants.ISSUE_RESOLVED, PmConstants.ISSUE_CANCELLED),
            PmConstants.ISSUE_RESOLVED, Set.of(PmConstants.ISSUE_CLOSED));

    private final PmProjectIssueMapper issueMapper;
    private final PmProjectPhaseMapper phaseMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ISysDictTypeService dictTypeService;

    public PmProjectIssueServiceImpl(PmProjectIssueMapper issueMapper,
                                     PmProjectPhaseMapper phaseMapper,
                                     IPmProjectService projectService,
                                     BusinessNumberService businessNumberService,
                                     ISysDictTypeService dictTypeService)
    {
        this.issueMapper = issueMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.dictTypeService = dictTypeService;
    }

    @Override
    public IPage<PmProjectIssue> pageIssues(Page<PmProjectIssue> page, PmProjectIssue query)
    {
        LambdaQueryWrapper<PmProjectIssue> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectIssue::getProjectId, query.getProjectId())
                    .eq(query.getPhaseId() != null, PmProjectIssue::getPhaseId, query.getPhaseId())
                    .eq(query.getTaskId() != null, PmProjectIssue::getTaskId, query.getTaskId())
                    .eq(query.getOwnerUserId() != null, PmProjectIssue::getOwnerUserId, query.getOwnerUserId())
                    .eq(StringUtils.hasText(query.getStatus()), PmProjectIssue::getStatus, query.getStatus())
                    .eq(StringUtils.hasText(query.getIssueType()), PmProjectIssue::getIssueType, query.getIssueType())
                    .eq(StringUtils.hasText(query.getSeverity()), PmProjectIssue::getSeverity, query.getSeverity())
                    .like(StringUtils.hasText(query.getIssueNo()), PmProjectIssue::getIssueNo, query.getIssueNo())
                    .like(StringUtils.hasText(query.getTitle()), PmProjectIssue::getTitle, query.getTitle());
        }
        if (query != null && query.getProjectId() != null)
        {
            projectService.requireProjectReadAccess(query.getProjectId());
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmProjectIssue::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectIssue::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectIssue::getGmtCreate);
        return issueMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectIssue getIssueById(Long id)
    {
        return requireIssue(id);
    }

    @Override
    public List<PmProjectIssue> listProjectIssues(Long projectId, String status)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectIssue> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectIssue::getProjectId, projectId)
                .eq(StringUtils.hasText(status), PmProjectIssue::getStatus, status)
                .orderByDesc(PmProjectIssue::getGmtCreate);
        return issueMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createIssue(PmIssueSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        if (!StringUtils.hasText(dto.getTitle()))
        {
            throw new ServiceException("问题标题不能为空");
        }
        if (!StringUtils.hasText(dto.getDescription()))
        {
            throw new ServiceException("问题描述不能为空");
        }
        if (dto.getOwnerUserId() == null)
        {
            throw new ServiceException("问题责任人不能为空");
        }
        String issueType = requireDictValue(DICT_ISSUE_TYPE, dto.getIssueType(), "问题类型");
        String severity = requireDictValue(DICT_ISSUE_SEVERITY, dto.getSeverity(), "严重程度");
        validatePhaseBelongsToProject(dto.getProjectId(), dto.getPhaseId());

        PmProjectIssue issue = new PmProjectIssue();
        issue.setProjectId(dto.getProjectId());
        issue.setPhaseId(dto.getPhaseId());
        issue.setTaskId(dto.getTaskId());
        issue.setIssueNo(businessNumberService.generate(PmConstants.NUMBER_ISSUE, Map.of()));
        issue.setIssueType(issueType);
        issue.setSeverity(severity);
        issue.setTitle(dto.getTitle());
        issue.setDescription(dto.getDescription());
        issue.setImpactScope(dto.getImpactScope());
        issue.setTemporaryAction(dto.getTemporaryAction());
        issue.setRootCause(dto.getRootCause());
        issue.setSolution(dto.getSolution());
        issue.setOwnerUserId(dto.getOwnerUserId());
        issue.setPlanResolveDate(dto.getPlanResolveDate());
        issue.setStatus(PmConstants.ISSUE_OPEN);
        issue.setRemark(dto.getRemark());
        issueMapper.insert(issue);
        return issue.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateIssue(PmIssueSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("问题ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "项目问题");
        PmProjectIssue issue = requireIssue(dto.getId());
        projectService.requireEditableProject(issue.getProjectId());
        if (PmConstants.ISSUE_CLOSED.equals(issue.getStatus())
                || PmConstants.ISSUE_CANCELLED.equals(issue.getStatus()))
        {
            throw new ServiceException("已关闭或已取消的问题不允许修改");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), issue.getProjectId()))
        {
            throw new ServiceException("问题不允许跨项目移动");
        }
        if (dto.getPhaseId() != null)
        {
            validatePhaseBelongsToProject(issue.getProjectId(), dto.getPhaseId());
            issue.setPhaseId(dto.getPhaseId());
        }
        if (dto.getTaskId() != null)
        {
            issue.setTaskId(dto.getTaskId());
        }
        if (StringUtils.hasText(dto.getIssueType()))
        {
            issue.setIssueType(requireDictValue(DICT_ISSUE_TYPE, dto.getIssueType(), "问题类型"));
        }
        if (StringUtils.hasText(dto.getSeverity()))
        {
            issue.setSeverity(requireDictValue(DICT_ISSUE_SEVERITY, dto.getSeverity(), "严重程度"));
        }
        if (StringUtils.hasText(dto.getTitle()))
        {
            issue.setTitle(dto.getTitle());
        }
        if (StringUtils.hasText(dto.getDescription()))
        {
            issue.setDescription(dto.getDescription());
        }
        if (dto.getImpactScope() != null)
        {
            issue.setImpactScope(dto.getImpactScope());
        }
        if (dto.getTemporaryAction() != null)
        {
            issue.setTemporaryAction(dto.getTemporaryAction());
        }
        if (dto.getRootCause() != null)
        {
            issue.setRootCause(dto.getRootCause());
        }
        if (dto.getSolution() != null)
        {
            issue.setSolution(dto.getSolution());
        }
        if (dto.getOwnerUserId() != null)
        {
            issue.setOwnerUserId(dto.getOwnerUserId());
        }
        if (dto.getPlanResolveDate() != null)
        {
            issue.setPlanResolveDate(dto.getPlanResolveDate());
        }
        if (dto.getRemark() != null)
        {
            issue.setRemark(dto.getRemark());
        }
        issue.setVersion(dto.getVersion());
        int rows = issueMapper.updateById(issue);
        OptimisticLockUtils.checkUpdated(rows, "项目问题");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteIssues(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的问题");
        }
        for (Long id : ids)
        {
            PmProjectIssue issue = requireIssue(id);
            projectService.requireEditableProject(issue.getProjectId());
            if (!PmConstants.ISSUE_OPEN.equals(issue.getStatus())
                    && !PmConstants.ISSUE_CANCELLED.equals(issue.getStatus()))
            {
                throw new ServiceException("仅待处理或已取消的问题允许删除：「" + issue.getTitle() + "」");
            }
        }
        for (Long id : ids)
        {
            issueMapper.deleteById(id);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, PmIssueStatusDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getStatus()))
        {
            throw new ServiceException("问题状态不能为空");
        }
        PmProjectIssue issue = requireIssue(id);
        projectService.requireEditableProject(issue.getProjectId());
        String from = issue.getStatus();
        String to = requireDictValue(DICT_ISSUE_STATUS, dto.getStatus(), "问题状态");
        if (!ISSUE_TRANSITIONS.getOrDefault(from, Set.of()).contains(to))
        {
            throw new ServiceException("问题状态不允许从 " + from + " 流转到 " + to);
        }
        if (PmConstants.ISSUE_RESOLVED.equals(to))
        {
            issue.setActualResolveDate(LocalDate.now());
        }
        if (PmConstants.ISSUE_CLOSED.equals(to))
        {
            issue.setClosedBy(SecurityUtils.getUserId());
        }
        if (StringUtils.hasText(dto.getRemark()))
        {
            issue.setRemark(dto.getRemark());
        }
        issue.setStatus(to);
        int rows = issueMapper.updateById(issue);
        OptimisticLockUtils.checkUpdated(rows, "项目问题");
        return true;
    }

    /* ================= 内部方法 ================= */

    private PmProjectIssue requireIssue(Long id)
    {
        PmProjectIssue issue = issueMapper.selectById(id);
        if (issue == null)
        {
            throw new ServiceException("问题不存在或已删除");
        }
        return issue;
    }

    private void validatePhaseBelongsToProject(Long projectId, Long phaseId)
    {
        if (phaseId == null)
        {
            return;
        }
        PmProjectPhase phase = phaseMapper.selectById(phaseId);
        if (phase == null || !Objects.equals(phase.getProjectId(), projectId))
        {
            throw new ServiceException("阶段不存在或不属于该项目");
        }
    }

    /**
     * 取值必须命中字典 erp_pm_issue_* 的字典值（V1 只认种子值，不做自由文本）。
     */
    private String requireDictValue(String dictType, String value, String label)
    {
        if (!StringUtils.hasText(value))
        {
            throw new ServiceException(label + "不能为空");
        }
        List<SysDictData> dictData = dictTypeService.selectDictDataByType(dictType);
        if (dictData == null || dictData.isEmpty())
        {
            throw new ServiceException("字典 " + dictType + " 未配置，请联系管理员");
        }
        boolean matched = dictData.stream()
                .anyMatch(item -> value.equals(item.getDictValue()));
        if (!matched)
        {
            throw new ServiceException(label + "不在字典 " + dictType + " 的取值范围内：" + value);
        }
        return value;
    }
}
