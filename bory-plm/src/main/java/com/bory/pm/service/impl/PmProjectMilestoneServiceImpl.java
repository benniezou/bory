package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectMilestone;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmMilestoneSaveDTO;
import com.bory.pm.domain.dto.PmMilestoneStatusDTO;
import com.bory.pm.mapper.PmProjectMilestoneMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.service.IPmProjectMilestoneService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDictTypeService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目里程碑服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmProjectMilestoneServiceImpl implements IPmProjectMilestoneService
{
    /** 字典：里程碑状态 */
    private static final String DICT_MILESTONE_STATUS = "erp_pm_milestone_status";

    /** 里程碑状态（与字典 erp_pm_milestone_status 种子值一致） */
    private static final String MILESTONE_PENDING = "PENDING";
    private static final String MILESTONE_ACHIEVED = "ACHIEVED";
    private static final String MILESTONE_MISSED = "MISSED";
    private static final String MILESTONE_CANCELLED = "CANCELLED";

    /**
     * 里程碑状态机：PENDING→ACHIEVED/MISSED/CANCELLED，MISSED→ACHIEVED/CANCELLED，
     * ACHIEVED/CANCELLED 为终态。
     */
    private static final Map<String, Set<String>> MILESTONE_TRANSITIONS = Map.of(
            MILESTONE_PENDING, Set.of(MILESTONE_ACHIEVED, MILESTONE_MISSED, MILESTONE_CANCELLED),
            MILESTONE_MISSED, Set.of(MILESTONE_ACHIEVED, MILESTONE_CANCELLED));

    private final PmProjectMilestoneMapper milestoneMapper;
    private final PmProjectPhaseMapper phaseMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ISysDictTypeService dictTypeService;

    public PmProjectMilestoneServiceImpl(PmProjectMilestoneMapper milestoneMapper,
                                         PmProjectPhaseMapper phaseMapper,
                                         IPmProjectService projectService,
                                         BusinessNumberService businessNumberService,
                                         ISysDictTypeService dictTypeService)
    {
        this.milestoneMapper = milestoneMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.dictTypeService = dictTypeService;
    }

    @Override
    public IPage<PmProjectMilestone> pageMilestones(Page<PmProjectMilestone> page, PmProjectMilestone query)
    {
        LambdaQueryWrapper<PmProjectMilestone> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectMilestone::getProjectId, query.getProjectId())
                    .eq(query.getPhaseId() != null, PmProjectMilestone::getPhaseId, query.getPhaseId())
                    .eq(query.getOwnerUserId() != null, PmProjectMilestone::getOwnerUserId, query.getOwnerUserId())
                    .eq(StringUtils.hasText(query.getStatus()), PmProjectMilestone::getStatus, query.getStatus())
                    .like(StringUtils.hasText(query.getMilestoneCode()),
                            PmProjectMilestone::getMilestoneCode, query.getMilestoneCode())
                    .like(StringUtils.hasText(query.getMilestoneName()),
                            PmProjectMilestone::getMilestoneName, query.getMilestoneName());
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
                    wrapper.eq(PmProjectMilestone::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectMilestone::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByAsc(PmProjectMilestone::getPlannedDate).orderByDesc(PmProjectMilestone::getGmtCreate);
        return milestoneMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectMilestone getMilestoneById(Long id)
    {
        return requireMilestone(id);
    }

    @Override
    public List<PmProjectMilestone> listProjectMilestones(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectMilestone> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectMilestone::getProjectId, projectId)
                .orderByAsc(PmProjectMilestone::getPlannedDate);
        return milestoneMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createMilestone(PmMilestoneSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        if (!StringUtils.hasText(dto.getMilestoneName()))
        {
            throw new ServiceException("里程碑名称不能为空");
        }
        validatePhaseBelongsToProject(dto.getProjectId(), dto.getPhaseId());
        String milestoneCode = StringUtils.hasText(dto.getMilestoneCode())
                ? dto.getMilestoneCode().trim()
                : businessNumberService.generate(PmConstants.NUMBER_MILESTONE, Map.of());

        PmProjectMilestone milestone = new PmProjectMilestone();
        milestone.setProjectId(dto.getProjectId());
        milestone.setPhaseId(dto.getPhaseId());
        milestone.setMilestoneCode(milestoneCode);
        milestone.setMilestoneName(dto.getMilestoneName());
        milestone.setPlannedDate(dto.getPlannedDate());
        milestone.setOwnerUserId(dto.getOwnerUserId());
        milestone.setStatus(defaultDictValue(DICT_MILESTONE_STATUS, "里程碑状态"));
        milestone.setAcceptanceDesc(dto.getAcceptanceDesc());
        milestone.setRemark(dto.getRemark());
        try
        {
            milestoneMapper.insert(milestone);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("里程碑编码已存在：" + milestoneCode);
        }
        return milestone.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMilestone(PmMilestoneSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("里程碑ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "项目里程碑");
        PmProjectMilestone milestone = requireMilestone(dto.getId());
        projectService.requireEditableProject(milestone.getProjectId());
        if (MILESTONE_ACHIEVED.equals(milestone.getStatus())
                || MILESTONE_CANCELLED.equals(milestone.getStatus()))
        {
            throw new ServiceException("已达成或已取消的里程碑不允许修改");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), milestone.getProjectId()))
        {
            throw new ServiceException("里程碑不允许跨项目移动");
        }
        if (dto.getPhaseId() != null)
        {
            validatePhaseBelongsToProject(milestone.getProjectId(), dto.getPhaseId());
            milestone.setPhaseId(dto.getPhaseId());
        }
        if (StringUtils.hasText(dto.getMilestoneCode())
                && !Objects.equals(dto.getMilestoneCode().trim(), milestone.getMilestoneCode()))
        {
            milestone.setMilestoneCode(dto.getMilestoneCode().trim());
        }
        if (StringUtils.hasText(dto.getMilestoneName()))
        {
            milestone.setMilestoneName(dto.getMilestoneName());
        }
        if (dto.getPlannedDate() != null)
        {
            milestone.setPlannedDate(dto.getPlannedDate());
        }
        if (dto.getOwnerUserId() != null)
        {
            milestone.setOwnerUserId(dto.getOwnerUserId());
        }
        if (dto.getAcceptanceDesc() != null)
        {
            milestone.setAcceptanceDesc(dto.getAcceptanceDesc());
        }
        if (dto.getRemark() != null)
        {
            milestone.setRemark(dto.getRemark());
        }
        milestone.setVersion(dto.getVersion());
        int rows;
        try
        {
            rows = milestoneMapper.updateById(milestone);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("里程碑编码已存在：" + milestone.getMilestoneCode());
        }
        OptimisticLockUtils.checkUpdated(rows, "项目里程碑");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteMilestones(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的里程碑");
        }
        for (Long id : ids)
        {
            PmProjectMilestone milestone = requireMilestone(id);
            projectService.requireEditableProject(milestone.getProjectId());
            if (!MILESTONE_PENDING.equals(milestone.getStatus())
                    && !MILESTONE_CANCELLED.equals(milestone.getStatus()))
            {
                throw new ServiceException("仅待达成或已取消的里程碑允许删除：「"
                        + milestone.getMilestoneName() + "」");
            }
        }
        for (Long id : ids)
        {
            milestoneMapper.deleteById(id);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, PmMilestoneStatusDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getStatus()))
        {
            throw new ServiceException("里程碑状态不能为空");
        }
        PmProjectMilestone milestone = requireMilestone(id);
        projectService.requireEditableProject(milestone.getProjectId());
        String from = milestone.getStatus();
        String to = requireDictValue(DICT_MILESTONE_STATUS, dto.getStatus(), "里程碑状态");
        if (!MILESTONE_TRANSITIONS.getOrDefault(from, Set.of()).contains(to))
        {
            throw new ServiceException("里程碑状态不允许从 " + from + " 流转到 " + to);
        }
        milestone.setStatus(to);
        if (MILESTONE_ACHIEVED.equals(to))
        {
            milestone.setActualDate(dto.getActualDate() == null ? LocalDate.now() : dto.getActualDate());
        }
        if (StringUtils.hasText(dto.getRemark()))
        {
            milestone.setRemark(dto.getRemark());
        }
        int rows = milestoneMapper.updateById(milestone);
        OptimisticLockUtils.checkUpdated(rows, "项目里程碑");
        return true;
    }

    /* ================= 内部方法 ================= */

    private PmProjectMilestone requireMilestone(Long id)
    {
        PmProjectMilestone milestone = milestoneMapper.selectById(id);
        if (milestone == null)
        {
            throw new ServiceException("里程碑不存在或已删除");
        }
        return milestone;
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

    private String requireDictValue(String dictType, String value, String label)
    {
        if (!StringUtils.hasText(value))
        {
            throw new ServiceException(label + "不能为空");
        }
        List<SysDictData> dictData = requireDictData(dictType, label);
        boolean matched = dictData.stream()
                .anyMatch(item -> value.equals(item.getDictValue()));
        if (!matched)
        {
            throw new ServiceException(label + "不在字典 " + dictType + " 的取值范围内：" + value);
        }
        return value;
    }

    /**
     * 字典默认值：优先 is_default=Y，其次取第一条（种子值 PENDING）。
     */
    private String defaultDictValue(String dictType, String label)
    {
        List<SysDictData> dictData = requireDictData(dictType, label);
        return dictData.stream()
                .filter(item -> "Y".equals(item.getIsDefault()))
                .map(SysDictData::getDictValue)
                .findFirst()
                .orElse(dictData.get(0).getDictValue());
    }

    private List<SysDictData> requireDictData(String dictType, String label)
    {
        List<SysDictData> dictData = dictTypeService.selectDictDataByType(dictType);
        if (dictData == null || dictData.isEmpty())
        {
            throw new ServiceException("字典 " + dictType + " 未配置，" + label + "无法校验");
        }
        return dictData;
    }
}
