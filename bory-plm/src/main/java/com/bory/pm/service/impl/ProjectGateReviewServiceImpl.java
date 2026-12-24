package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectGateReview;
import com.bory.pm.domain.ProjectPhase;
import com.bory.pm.domain.dto.GateReviewSaveDTO;
import com.bory.pm.mapper.ProjectGateReviewMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.service.IProjectGateReviewService;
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
 * 项目阶段评审服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class ProjectGateReviewServiceImpl implements IProjectGateReviewService
{
    /** 字典：阶段评审结果 */
    private static final String DICT_GATE_RESULT = "erp_pm_gate_result";

    /** 允许进入下一阶段的评审结果 */
    private static final Set<String> GATE_PASS_SET =
            Set.of(ProjectConstants.GATE_PASS, ProjectConstants.GATE_CONDITIONAL_PASS);

    /** 评审类型（pm_project_gate_review.review_type 口径） */
    private static final Set<String> REVIEW_TYPES = Set.of("ENTRY", "EXIT", "ADHOC");
    private static final String DEFAULT_REVIEW_TYPE = "EXIT";

    private final ProjectGateReviewMapper gateReviewMapper;
    private final ProjectPhaseMapper phaseMapper;
    private final IProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final IDictTypeService dictTypeService;
    private final ObjectMapper objectMapper;

    public ProjectGateReviewServiceImpl(ProjectGateReviewMapper gateReviewMapper,
                                          ProjectPhaseMapper phaseMapper,
                                          IProjectService projectService,
                                          BusinessNumberService businessNumberService,
                                          IDictTypeService dictTypeService,
                                          ObjectMapper objectMapper)
    {
        this.gateReviewMapper = gateReviewMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.dictTypeService = dictTypeService;
        this.objectMapper = objectMapper;
    }

    @Override
    public IPage<ProjectGateReview> pageReviews(Page<ProjectGateReview> page, ProjectGateReview query)
    {
        LambdaQueryWrapper<ProjectGateReview> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, ProjectGateReview::getProjectId, query.getProjectId())
                    .eq(query.getPhaseId() != null, ProjectGateReview::getPhaseId, query.getPhaseId())
                    .eq(query.getReviewerUserId() != null,
                            ProjectGateReview::getReviewerUserId, query.getReviewerUserId())
                    .eq(StringUtils.hasText(query.getReviewType()),
                            ProjectGateReview::getReviewType, query.getReviewType())
                    .eq(StringUtils.hasText(query.getReviewResult()),
                            ProjectGateReview::getReviewResult, query.getReviewResult())
                    .like(StringUtils.hasText(query.getReviewNo()),
                            ProjectGateReview::getReviewNo, query.getReviewNo());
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
                    wrapper.eq(ProjectGateReview::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(ProjectGateReview::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(ProjectGateReview::getReviewedAt);
        return gateReviewMapper.selectPage(page, wrapper);
    }

    @Override
    public ProjectGateReview getReviewById(Long id)
    {
        ProjectGateReview review = gateReviewMapper.selectById(id);
        if (review == null)
        {
            throw new ServiceException("阶段评审记录不存在或已删除");
        }
        return review;
    }

    @Override
    public List<ProjectGateReview> listProjectReviews(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<ProjectGateReview> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectGateReview::getProjectId, projectId)
                .orderByDesc(ProjectGateReview::getReviewedAt);
        return gateReviewMapper.selectList(wrapper);
    }

    @Override
    public List<ProjectGateReview> listPhaseReviews(Long phaseId)
    {
        LambdaQueryWrapper<ProjectGateReview> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectGateReview::getPhaseId, phaseId)
                .orderByDesc(ProjectGateReview::getReviewedAt);
        return gateReviewMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitReview(GateReviewSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        // pm_project_gate_review.phase_id 为 NOT NULL，评审必须挂在阶段上
        if (dto.getPhaseId() == null)
        {
            throw new ServiceException("评审关联阶段不能为空");
        }
        ProjectPhase phase = phaseMapper.selectById(dto.getPhaseId());
        if (phase == null || !Objects.equals(phase.getProjectId(), dto.getProjectId()))
        {
            throw new ServiceException("阶段不存在或不属于该项目");
        }
        String reviewResult = requireDictValue(DICT_GATE_RESULT, dto.getReviewResult(), "评审结果");
        String reviewType = StringUtils.hasText(dto.getReviewType())
                ? dto.getReviewType() : DEFAULT_REVIEW_TYPE;
        if (!REVIEW_TYPES.contains(reviewType))
        {
            throw new ServiceException("评审类型仅支持 ENTRY/EXIT/ADHOC");
        }
        int nextPhaseAllowed = GATE_PASS_SET.contains(reviewResult) ? 1 : 0;
        // Q116：评审人只能署真人——缺省取当前登录人，显式传入时也必须等于当前登录人，封堵代签
        Long currentUserId = SecurityUtils.getUserId();
        if (dto.getReviewerUserId() != null && !Objects.equals(dto.getReviewerUserId(), currentUserId))
        {
            throw new ServiceException("评审人只能为当前操作者本人，不允许代他人登记评审");
        }

        ProjectGateReview review = new ProjectGateReview();
        review.setProjectId(dto.getProjectId());
        review.setPhaseId(dto.getPhaseId());
        review.setReviewNo(businessNumberService.generate(ProjectConstants.NUMBER_REVIEW, Map.of()));
        review.setReviewType(reviewType);
        review.setReviewResult(reviewResult);
        review.setReviewSummary(dto.getReviewSummary());
        review.setReviewerUserId(currentUserId);
        review.setReviewedAt(dto.getReviewedAt() == null
                ? LocalDateTime.now() : dto.getReviewedAt());
        review.setConditionItems(validateJson(dto.getConditionItems(), "整改项"));
        review.setNextPhaseAllowed(nextPhaseAllowed);
        review.setRemark(dto.getRemark());
        gateReviewMapper.insert(review);

        // 评审结果回写阶段：gate_result + allow_next_phase（PASS/CONDITIONAL_PASS→1，FAIL→0）
        LambdaUpdateWrapper<ProjectPhase> update = Wrappers.lambdaUpdate();
        update.set(ProjectPhase::getGateResult, reviewResult)
                .set(ProjectPhase::getAllowNextPhase, nextPhaseAllowed)
                .eq(ProjectPhase::getId, dto.getPhaseId());
        phaseMapper.update(null, update);
        return review.getId();
    }

    /* ================= 内部方法 ================= */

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
        List<DictData> dictData = dictTypeService.selectDictDataByType(dictType);
        if (dictData == null || dictData.isEmpty())
        {
            throw new ServiceException("字典 " + dictType + " 未配置，" + label + "无法校验");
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
