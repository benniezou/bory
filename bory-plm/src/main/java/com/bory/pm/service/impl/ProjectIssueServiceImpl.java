package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectIssue;
import com.bory.pm.domain.ProjectPhase;
import com.bory.pm.domain.dto.IssueSaveDTO;
import com.bory.pm.domain.dto.IssueStatusDTO;
import com.bory.pm.mapper.ProjectIssueMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.service.IProjectIssueService;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDictTypeService;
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
public class ProjectIssueServiceImpl implements IProjectIssueService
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
            ProjectConstants.ISSUE_OPEN, Set.of(ProjectConstants.ISSUE_IN_PROGRESS, ProjectConstants.ISSUE_CANCELLED),
            ProjectConstants.ISSUE_IN_PROGRESS, Set.of(ProjectConstants.ISSUE_RESOLVED, ProjectConstants.ISSUE_CANCELLED),
            ProjectConstants.ISSUE_RESOLVED, Set.of(ProjectConstants.ISSUE_CLOSED));

    private final ProjectIssueMapper issueMapper;
    private final ProjectPhaseMapper phaseMapper;
    private final IProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final IDictTypeService dictTypeService;

    public ProjectIssueServiceImpl(ProjectIssueMapper issueMapper,
                                     ProjectPhaseMapper phaseMapper,
                                     IProjectService projectService,
                                     BusinessNumberService businessNumberService,
                                     IDictTypeService dictTypeService)
    {
        this.issueMapper = issueMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.dictTypeService = dictTypeService;
    }

    @Override
    public IPage<ProjectIssue> pageIssues(Page<ProjectIssue> page, ProjectIssue query)
    {
        LambdaQueryWrapper<ProjectIssue> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, ProjectIssue::getProjectId, query.getProjectId())
                    .eq(query.getPhaseId() != null, ProjectIssue::getPhaseId, query.getPhaseId())
                    .eq(query.getTaskId() != null, ProjectIssue::getTaskId, query.getTaskId())
                    .eq(query.getOwnerUserId() != null, ProjectIssue::getOwnerUserId, query.getOwnerUserId())
                    .eq(StringUtils.hasText(query.getStatus()), ProjectIssue::getStatus, query.getStatus())
                    .eq(StringUtils.hasText(query.getIssueType()), ProjectIssue::getIssueType, query.getIssueType())
                    .eq(StringUtils.hasText(query.getSeverity()), ProjectIssue::getSeverity, query.getSeverity())
                    .like(StringUtils.hasText(query.getIssueNo()), ProjectIssue::getIssueNo, query.getIssueNo())
                    .like(StringUtils.hasText(query.getTitle()), ProjectIssue::getTitle, query.getTitle());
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
                    wrapper.eq(ProjectIssue::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(ProjectIssue::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(ProjectIssue::getGmtCreate);
        return issueMapper.selectPage(page, wrapper);
    }

    @Override
    public ProjectIssue getIssueById(Long id)
    {
        return requireIssue(id);
    }

    @Override
    public List<ProjectIssue> listProjectIssues(Long projectId, String status)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<ProjectIssue> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectIssue::getProjectId, projectId)
                .eq(StringUtils.hasText(status), ProjectIssue::getStatus, status)
                .orderByDesc(ProjectIssue::getGmtCreate);
        return issueMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createIssue(IssueSaveDTO dto)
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

        ProjectIssue issue = new ProjectIssue();
        issue.setProjectId(dto.getProjectId());
        issue.setPhaseId(dto.getPhaseId());
        issue.setTaskId(dto.getTaskId());
        issue.setIssueNo(businessNumberService.generate(ProjectConstants.NUMBER_ISSUE, Map.of()));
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
        issue.setStatus(ProjectConstants.ISSUE_OPEN);
        issue.setRemark(dto.getRemark());
        issueMapper.insert(issue);
        return issue.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateIssue(IssueSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("问题ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "项目问题");
        ProjectIssue issue = requireIssue(dto.getId());
        projectService.requireEditableProject(issue.getProjectId());
        if (ProjectConstants.ISSUE_CLOSED.equals(issue.getStatus())
                || ProjectConstants.ISSUE_CANCELLED.equals(issue.getStatus()))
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
            ProjectIssue issue = requireIssue(id);
            projectService.requireEditableProject(issue.getProjectId());
            if (!ProjectConstants.ISSUE_OPEN.equals(issue.getStatus())
                    && !ProjectConstants.ISSUE_CANCELLED.equals(issue.getStatus()))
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
    public boolean changeStatus(Long id, IssueStatusDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getStatus()))
        {
            throw new ServiceException("问题状态不能为空");
        }
        ProjectIssue issue = requireIssue(id);
        projectService.requireEditableProject(issue.getProjectId());
        String from = issue.getStatus();
        String to = requireDictValue(DICT_ISSUE_STATUS, dto.getStatus(), "问题状态");
        if (!ISSUE_TRANSITIONS.getOrDefault(from, Set.of()).contains(to))
        {
            throw new ServiceException("问题状态不允许从 " + from + " 流转到 " + to);
        }
        if (ProjectConstants.ISSUE_RESOLVED.equals(to))
        {
            issue.setActualResolveDate(LocalDate.now());
        }
        if (ProjectConstants.ISSUE_CLOSED.equals(to))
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

    private ProjectIssue requireIssue(Long id)
    {
        ProjectIssue issue = issueMapper.selectById(id);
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
        ProjectPhase phase = phaseMapper.selectById(phaseId);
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
        List<DictData> dictData = dictTypeService.selectDictDataByType(dictType);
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
