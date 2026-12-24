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
import com.bory.pm.domain.ProjectChange;
import com.bory.pm.domain.dto.ChangeSaveDTO;
import com.bory.pm.domain.dto.ChangeStatusDTO;
import com.bory.pm.mapper.ProjectChangeMapper;
import com.bory.pm.service.IProjectChangeService;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDictTypeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目变更服务实现
 * <p>
 * V1 只做变更留痕与状态流转，审批通过不自动回写项目/预算/进度数据。
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class ProjectChangeServiceImpl implements IProjectChangeService
{
    /** 字典：变更类型 */
    private static final String DICT_CHANGE_TYPE = "erp_pm_change_type";
    /** 字典：变更状态 */
    private static final String DICT_CHANGE_STATUS = "erp_pm_change_status";

    /** 变更状态（与字典 erp_pm_change_status 种子值一致） */
    private static final String CHANGE_DRAFT = "DRAFT";
    private static final String CHANGE_SUBMITTED = "SUBMITTED";
    private static final String CHANGE_APPROVED = "APPROVED";
    private static final String CHANGE_REJECTED = "REJECTED";
    private static final String CHANGE_CANCELLED = "CANCELLED";

    /**
     * 变更状态机：DRAFT→SUBMITTED/CANCELLED，SUBMITTED→APPROVED/REJECTED/CANCELLED，
     * REJECTED→DRAFT/CANCELLED，APPROVED/CANCELLED 为终态。
     */
    private static final Map<String, Set<String>> CHANGE_TRANSITIONS = Map.of(
            CHANGE_DRAFT, Set.of(CHANGE_SUBMITTED, CHANGE_CANCELLED),
            CHANGE_SUBMITTED, Set.of(CHANGE_APPROVED, CHANGE_REJECTED, CHANGE_CANCELLED),
            CHANGE_REJECTED, Set.of(CHANGE_DRAFT, CHANGE_CANCELLED));

    private final ProjectChangeMapper changeMapper;
    private final IProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final IDictTypeService dictTypeService;
    private final ObjectMapper objectMapper;

    public ProjectChangeServiceImpl(ProjectChangeMapper changeMapper,
                                      IProjectService projectService,
                                      BusinessNumberService businessNumberService,
                                      IDictTypeService dictTypeService,
                                      ObjectMapper objectMapper)
    {
        this.changeMapper = changeMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.dictTypeService = dictTypeService;
        this.objectMapper = objectMapper;
    }

    @Override
    public IPage<ProjectChange> pageChanges(Page<ProjectChange> page, ProjectChange query)
    {
        LambdaQueryWrapper<ProjectChange> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, ProjectChange::getProjectId, query.getProjectId())
                    .eq(query.getApplicantUserId() != null,
                            ProjectChange::getApplicantUserId, query.getApplicantUserId())
                    .eq(StringUtils.hasText(query.getChangeType()),
                            ProjectChange::getChangeType, query.getChangeType())
                    .eq(StringUtils.hasText(query.getApprovalStatus()),
                            ProjectChange::getApprovalStatus, query.getApprovalStatus())
                    .like(StringUtils.hasText(query.getChangeNo()),
                            ProjectChange::getChangeNo, query.getChangeNo());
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
                    wrapper.eq(ProjectChange::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(ProjectChange::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(ProjectChange::getGmtCreate);
        return changeMapper.selectPage(page, wrapper);
    }

    @Override
    public ProjectChange getChangeById(Long id)
    {
        return requireChange(id);
    }

    @Override
    public List<ProjectChange> listProjectChanges(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<ProjectChange> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectChange::getProjectId, projectId)
                .orderByDesc(ProjectChange::getGmtCreate);
        return changeMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createChange(ChangeSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        String changeType = requireDictValue(DICT_CHANGE_TYPE, dto.getChangeType(), "变更类型");
        if (!StringUtils.hasText(dto.getChangeReason()))
        {
            throw new ServiceException("变更原因不能为空");
        }
        ProjectChange change = new ProjectChange();
        change.setProjectId(dto.getProjectId());
        change.setChangeNo(businessNumberService.generate(ProjectConstants.NUMBER_CHANGE, Map.of()));
        change.setChangeType(changeType);
        change.setChangeReason(dto.getChangeReason());
        change.setBeforeData(validateJson(dto.getBeforeData(), "变更前数据快照"));
        change.setAfterData(validateJson(dto.getAfterData(), "变更后数据快照"));
        change.setImpactAnalysis(dto.getImpactAnalysis());
        change.setApplicantUserId(SecurityUtils.getUserId());
        change.setReviewerUserId(dto.getReviewerUserId());
        change.setApprovalStatus(defaultDictValue(DICT_CHANGE_STATUS, "变更状态"));
        change.setEffectiveAt(dto.getEffectiveAt());
        change.setRelatedRequirementId(dto.getRelatedRequirementId());
        change.setRelatedBomVersionId(dto.getRelatedBomVersionId());
        change.setRelatedBudgetId(dto.getRelatedBudgetId());
        change.setRemark(dto.getRemark());
        changeMapper.insert(change);
        return change.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateChange(ChangeSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("变更ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "项目变更");
        ProjectChange change = requireChange(dto.getId());
        projectService.requireEditableProject(change.getProjectId());
        if (!CHANGE_DRAFT.equals(change.getApprovalStatus())
                && !CHANGE_REJECTED.equals(change.getApprovalStatus()))
        {
            throw new ServiceException("仅草稿或已驳回的变更允许修改");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), change.getProjectId()))
        {
            throw new ServiceException("变更不允许跨项目移动");
        }
        if (StringUtils.hasText(dto.getChangeType()))
        {
            change.setChangeType(requireDictValue(DICT_CHANGE_TYPE, dto.getChangeType(), "变更类型"));
        }
        if (StringUtils.hasText(dto.getChangeReason()))
        {
            change.setChangeReason(dto.getChangeReason());
        }
        if (dto.getBeforeData() != null)
        {
            change.setBeforeData(validateJson(dto.getBeforeData(), "变更前数据快照"));
        }
        if (dto.getAfterData() != null)
        {
            change.setAfterData(validateJson(dto.getAfterData(), "变更后数据快照"));
        }
        if (dto.getImpactAnalysis() != null)
        {
            change.setImpactAnalysis(dto.getImpactAnalysis());
        }
        if (dto.getReviewerUserId() != null)
        {
            change.setReviewerUserId(dto.getReviewerUserId());
        }
        if (dto.getEffectiveAt() != null)
        {
            change.setEffectiveAt(dto.getEffectiveAt());
        }
        if (dto.getRelatedRequirementId() != null)
        {
            change.setRelatedRequirementId(dto.getRelatedRequirementId());
        }
        if (dto.getRelatedBomVersionId() != null)
        {
            change.setRelatedBomVersionId(dto.getRelatedBomVersionId());
        }
        if (dto.getRelatedBudgetId() != null)
        {
            change.setRelatedBudgetId(dto.getRelatedBudgetId());
        }
        if (dto.getRemark() != null)
        {
            change.setRemark(dto.getRemark());
        }
        change.setVersion(dto.getVersion());
        int rows = changeMapper.updateById(change);
        OptimisticLockUtils.checkUpdated(rows, "项目变更");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteChanges(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的变更");
        }
        for (Long id : ids)
        {
            ProjectChange change = requireChange(id);
            projectService.requireEditableProject(change.getProjectId());
            if (!CHANGE_DRAFT.equals(change.getApprovalStatus())
                    && !CHANGE_CANCELLED.equals(change.getApprovalStatus()))
            {
                throw new ServiceException("仅草稿或已取消的变更允许删除：「" + change.getChangeNo() + "」");
            }
        }
        for (Long id : ids)
        {
            changeMapper.deleteById(id);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, ChangeStatusDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getApprovalStatus()))
        {
            throw new ServiceException("变更状态不能为空");
        }
        ProjectChange change = requireChange(id);
        projectService.requireEditableProject(change.getProjectId());
        String from = change.getApprovalStatus();
        String to = requireDictValue(DICT_CHANGE_STATUS, dto.getApprovalStatus(), "变更状态");
        if (!CHANGE_TRANSITIONS.getOrDefault(from, Set.of()).contains(to))
        {
            throw new ServiceException("变更状态不允许从 " + from + " 流转到 " + to);
        }
        change.setApprovalStatus(to);
        if (StringUtils.hasText(dto.getReviewRemark()))
        {
            change.setReviewRemark(dto.getReviewRemark());
        }
        if (CHANGE_APPROVED.equals(to) || CHANGE_REJECTED.equals(to))
        {
            if (change.getReviewerUserId() == null)
            {
                change.setReviewerUserId(SecurityUtils.getUserId());
            }
            if (CHANGE_APPROVED.equals(to) && change.getEffectiveAt() == null)
            {
                change.setEffectiveAt(LocalDateTime.now());
            }
        }
        int rows = changeMapper.updateById(change);
        OptimisticLockUtils.checkUpdated(rows, "项目变更");
        return true;
    }

    /* ================= 内部方法 ================= */

    private ProjectChange requireChange(Long id)
    {
        ProjectChange change = changeMapper.selectById(id);
        if (change == null)
        {
            throw new ServiceException("变更不存在或已删除");
        }
        return change;
    }

    /**
     * 前后快照必须是合法 JSON 文本（库列为 json 类型），空串按无快照处理。
     */
    private String validateJson(String json, String label)
    {
        if (!StringUtils.hasText(json))
        {
            return null;
        }
        try
        {
            objectMapper.readTree(json);
        }
        catch (JacksonException e)
        {
            throw new ServiceException(label + "不是合法的 JSON：" + e.getMessage());
        }
        return json;
    }

    private String requireDictValue(String dictType, String value, String label)
    {
        if (!StringUtils.hasText(value))
        {
            throw new ServiceException(label + "不能为空");
        }
        boolean matched = dictValues(dictType, label).stream()
                .anyMatch(value::equals);
        if (!matched)
        {
            throw new ServiceException(label + "不在字典 " + dictType + " 的取值范围内：" + value);
        }
        return value;
    }

    /**
     * 字典默认值：优先 is_default=Y，其次取第一条（种子值 DRAFT）。
     */
    private String defaultDictValue(String dictType, String label)
    {
        List<DictData> dictData = requireDictData(dictType, label);
        return dictData.stream()
                .filter(item -> "Y".equals(item.getIsDefault()))
                .map(DictData::getDictValue)
                .findFirst()
                .orElse(dictData.get(0).getDictValue());
    }

    private List<String> dictValues(String dictType, String label)
    {
        return requireDictData(dictType, label).stream()
                .map(DictData::getDictValue)
                .toList();
    }

    private List<DictData> requireDictData(String dictType, String label)
    {
        List<DictData> dictData = dictTypeService.selectDictDataByType(dictType);
        if (dictData == null || dictData.isEmpty())
        {
            throw new ServiceException("字典 " + dictType + " 未配置，" + label + "无法校验");
        }
        return dictData;
    }
}
