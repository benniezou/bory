package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectRequirement;
import com.bory.pm.domain.dto.PmRequirementReviseDTO;
import com.bory.pm.domain.dto.PmRequirementSaveDTO;
import com.bory.pm.domain.vo.PmRequirementDetailVO;
import com.bory.pm.mapper.PmProjectRequirementMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.IPmRequirementService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目需求服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmRequirementServiceImpl implements IPmRequirementService
{
    /** erp_pm_requirement_type 字典值 */
    private static final Set<String> REQUIREMENT_TYPES =
            Set.of("FUNCTIONAL", "PERFORMANCE", "APPEARANCE", "PACKAGING", "OTHER");
    /** erp_pm_requirement_status 字典值 */
    private static final Set<String> REQUIREMENT_STATUSES =
            Set.of("DRAFT", "CONFIRMED", "IN_DEV", "VERIFIED", "CLOSED", "CANCELLED");
    /** erp_pm_requirement_source 字典值 */
    private static final Set<String> REQUIREMENT_SOURCES =
            Set.of("CUSTOMER", "SALES", "INTERNAL", "AFTERSALES");
    /** erp_pm_priority 字典值 */
    private static final Set<String> PRIORITIES = Set.of("LOW", "NORMAL", "HIGH", "URGENT");
    /** 字典默认值（is_default=Y） */
    private static final String DEFAULT_TYPE = "FUNCTIONAL";
    private static final String DEFAULT_STATUS = "DRAFT";
    private static final String DEFAULT_PRIORITY = "NORMAL";
    /** 历史版本状态：字典无 SUPERSEDED/OBSOLETE，用 CLOSED（已关闭）表示被新版本替代 */
    private static final String SUPERSEDED_STATUS = "CLOSED";

    private final PmProjectRequirementMapper requirementMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;

    public PmRequirementServiceImpl(PmProjectRequirementMapper requirementMapper,
                                    IPmProjectService projectService,
                                    BusinessNumberService businessNumberService)
    {
        this.requirementMapper = requirementMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<PmProjectRequirement> pageRequirements(Page<PmProjectRequirement> page,
                                                        PmProjectRequirement query)
    {
        LambdaQueryWrapper<PmProjectRequirement> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectRequirement::getProjectId, query.getProjectId())
                    .eq(StringUtils.hasText(query.getStatus()), PmProjectRequirement::getStatus, query.getStatus())
                    .eq(StringUtils.hasText(query.getRequirementType()),
                            PmProjectRequirement::getRequirementType, query.getRequirementType())
                    .eq(StringUtils.hasText(query.getSourceType()),
                            PmProjectRequirement::getSourceType, query.getSourceType())
                    .like(StringUtils.hasText(query.getRequirementNo()),
                            PmProjectRequirement::getRequirementNo, query.getRequirementNo())
                    .like(StringUtils.hasText(query.getRequirementName()),
                            PmProjectRequirement::getRequirementName, query.getRequirementName());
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
                    wrapper.eq(PmProjectRequirement::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectRequirement::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByAsc(PmProjectRequirement::getRequirementNo)
                .orderByDesc(PmProjectRequirement::getVersionNo);
        return requirementMapper.selectPage(page, wrapper);
    }

    @Override
    public PmRequirementDetailVO getRequirementDetail(Long id)
    {
        PmProjectRequirement requirement = requireRequirement(id);
        PmRequirementDetailVO vo = new PmRequirementDetailVO();
        vo.setRequirement(requirement);
        LambdaQueryWrapper<PmProjectRequirement> versionWrapper = Wrappers.lambdaQuery();
        versionWrapper.eq(PmProjectRequirement::getProjectId, requirement.getProjectId())
                .eq(PmProjectRequirement::getRequirementNo, requirement.getRequirementNo())
                .orderByDesc(PmProjectRequirement::getVersionNo);
        vo.setVersions(requirementMapper.selectList(versionWrapper));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRequirement(PmRequirementSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (!StringUtils.hasText(dto.getRequirementName()))
        {
            throw new ServiceException("需求名称不能为空");
        }
        if (!StringUtils.hasText(dto.getRequirementDesc()))
        {
            throw new ServiceException("需求内容不能为空");
        }
        if (!StringUtils.hasText(dto.getAcceptanceCriteria()))
        {
            throw new ServiceException("验收标准不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        String type = StringUtils.hasText(dto.getRequirementType()) ? dto.getRequirementType() : DEFAULT_TYPE;
        requireDict(REQUIREMENT_TYPES, type, "需求类型");
        String priority = StringUtils.hasText(dto.getPriority()) ? dto.getPriority() : DEFAULT_PRIORITY;
        requireDict(PRIORITIES, priority, "优先级");
        if (StringUtils.hasText(dto.getSourceType()))
        {
            requireDict(REQUIREMENT_SOURCES, dto.getSourceType(), "需求来源");
        }
        PmProjectRequirement requirement = new PmProjectRequirement();
        requirement.setProjectId(dto.getProjectId());
        requirement.setRequirementNo(businessNumberService.generate(PmConstants.NUMBER_REQUIREMENT, Map.of()));
        requirement.setRequirementType(type);
        requirement.setRequirementName(dto.getRequirementName());
        requirement.setRequirementDesc(dto.getRequirementDesc());
        requirement.setTargetValue(dto.getTargetValue());
        requirement.setAcceptanceCriteria(dto.getAcceptanceCriteria());
        requirement.setPriority(priority);
        requirement.setSourceType(dto.getSourceType());
        requirement.setVersionNo(1);
        requirement.setStatus(DEFAULT_STATUS);
        requirement.setRemark(dto.getRemark());
        requirementMapper.insert(requirement);
        return requirement.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reviseRequirement(Long id, PmRequirementReviseDTO dto)
    {
        if (dto == null)
        {
            throw new ServiceException("修订内容不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "需求");
        if (!StringUtils.hasText(dto.getChangeReason()))
        {
            throw new ServiceException("版本变更原因不能为空");
        }
        PmProjectRequirement current = requireRequirement(id);
        projectService.requireEditableProject(current.getProjectId());
        if (SUPERSEDED_STATUS.equals(current.getStatus()))
        {
            throw new ServiceException("该需求版本已关闭，不能修订");
        }
        requireLatestVersion(current);
        if (StringUtils.hasText(dto.getRequirementType()))
        {
            requireDict(REQUIREMENT_TYPES, dto.getRequirementType(), "需求类型");
        }
        if (StringUtils.hasText(dto.getPriority()))
        {
            requireDict(PRIORITIES, dto.getPriority(), "优先级");
        }
        if (StringUtils.hasText(dto.getSourceType()))
        {
            requireDict(REQUIREMENT_SOURCES, dto.getSourceType(), "需求来源");
        }
        String nextDesc = StringUtils.hasText(dto.getRequirementDesc())
                ? dto.getRequirementDesc() : current.getRequirementDesc();
        if (!StringUtils.hasText(nextDesc))
        {
            throw new ServiceException("需求内容不能为空");
        }
        String nextCriteria = StringUtils.hasText(dto.getAcceptanceCriteria())
                ? dto.getAcceptanceCriteria() : current.getAcceptanceCriteria();
        if (!StringUtils.hasText(nextCriteria))
        {
            throw new ServiceException("验收标准不能为空");
        }
        // 旧版本置为已关闭（替代），乐观锁校验后写入
        current.setStatus(SUPERSEDED_STATUS);
        current.setVersion(dto.getVersion());
        int rows = requirementMapper.updateById(current);
        OptimisticLockUtils.checkUpdated(rows, "需求");

        PmProjectRequirement next = new PmProjectRequirement();
        next.setProjectId(current.getProjectId());
        next.setRequirementNo(current.getRequirementNo());
        next.setRequirementType(StringUtils.hasText(dto.getRequirementType())
                ? dto.getRequirementType() : current.getRequirementType());
        next.setRequirementName(StringUtils.hasText(dto.getRequirementName())
                ? dto.getRequirementName() : current.getRequirementName());
        next.setRequirementDesc(nextDesc);
        next.setTargetValue(dto.getTargetValue() != null ? dto.getTargetValue() : current.getTargetValue());
        next.setAcceptanceCriteria(nextCriteria);
        next.setPriority(StringUtils.hasText(dto.getPriority()) ? dto.getPriority() : current.getPriority());
        next.setSourceType(StringUtils.hasText(dto.getSourceType()) ? dto.getSourceType() : current.getSourceType());
        next.setVersionNo(current.getVersionNo() + 1);
        next.setStatus(DEFAULT_STATUS);
        next.setChangeReason(dto.getChangeReason());
        next.setRemark(dto.getRemark() != null ? dto.getRemark() : current.getRemark());
        requirementMapper.insert(next);
        return next.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRequirement(PmRequirementSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("需求ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "需求");
        PmProjectRequirement requirement = requireRequirement(dto.getId());
        projectService.requireEditableProject(requirement.getProjectId());
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), requirement.getProjectId()))
        {
            throw new ServiceException("需求不允许跨项目移动");
        }
        if (SUPERSEDED_STATUS.equals(requirement.getStatus()))
        {
            throw new ServiceException("历史版本只读，请修订最新版本");
        }
        if (StringUtils.hasText(dto.getRequirementType()))
        {
            requireDict(REQUIREMENT_TYPES, dto.getRequirementType(), "需求类型");
            requirement.setRequirementType(dto.getRequirementType());
        }
        if (StringUtils.hasText(dto.getRequirementName()))
        {
            requirement.setRequirementName(dto.getRequirementName());
        }
        if (StringUtils.hasText(dto.getRequirementDesc()))
        {
            requirement.setRequirementDesc(dto.getRequirementDesc());
        }
        if (dto.getTargetValue() != null)
        {
            requirement.setTargetValue(dto.getTargetValue());
        }
        if (StringUtils.hasText(dto.getAcceptanceCriteria()))
        {
            requirement.setAcceptanceCriteria(dto.getAcceptanceCriteria());
        }
        if (StringUtils.hasText(dto.getPriority()))
        {
            requireDict(PRIORITIES, dto.getPriority(), "优先级");
            requirement.setPriority(dto.getPriority());
        }
        if (dto.getSourceType() != null)
        {
            if (StringUtils.hasText(dto.getSourceType()))
            {
                requireDict(REQUIREMENT_SOURCES, dto.getSourceType(), "需求来源");
            }
            requirement.setSourceType(dto.getSourceType());
        }
        if (dto.getRemark() != null)
        {
            requirement.setRemark(dto.getRemark());
        }
        requirement.setVersion(dto.getVersion());
        int rows = requirementMapper.updateById(requirement);
        OptimisticLockUtils.checkUpdated(rows, "需求");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRequirements(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的需求");
        }
        for (Long id : ids)
        {
            PmProjectRequirement requirement = requireRequirement(id);
            projectService.requireEditableProject(requirement.getProjectId());
        }
        for (Long id : ids)
        {
            requirementMapper.deleteById(id);
        }
        return true;
    }

    /* ================= 内部方法 ================= */

    private PmProjectRequirement requireRequirement(Long id)
    {
        PmProjectRequirement requirement = requirementMapper.selectById(id);
        if (requirement == null)
        {
            throw new ServiceException("需求不存在或已删除");
        }
        return requirement;
    }

    /**
     * 仅允许修订最新版本：存在同需求编号的更高版本时拒绝。
     */
    private void requireLatestVersion(PmProjectRequirement current)
    {
        LambdaQueryWrapper<PmProjectRequirement> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectRequirement::getProjectId, current.getProjectId())
                .eq(PmProjectRequirement::getRequirementNo, current.getRequirementNo())
                .gt(PmProjectRequirement::getVersionNo, current.getVersionNo());
        if (requirementMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("仅最新版本可以修订：「" + current.getRequirementNo() + "」");
        }
    }

    private void requireDict(Set<String> allowed, String value, String label)
    {
        if (!allowed.contains(value))
        {
            throw new ServiceException(label + "取值非法：" + value);
        }
    }
}
