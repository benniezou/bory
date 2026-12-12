package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectGateReview;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmGateReviewSaveDTO;
import com.bory.pm.mapper.PmProjectGateReviewMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.service.IPmProjectGateReviewService;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDictTypeService;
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
public class PmProjectGateReviewServiceImpl implements IPmProjectGateReviewService
{
    /** 字典：阶段评审结果 */
    private static final String DICT_GATE_RESULT = "erp_pm_gate_result";

    /** 允许进入下一阶段的评审结果 */
    private static final Set<String> GATE_PASS_SET =
            Set.of(PmConstants.GATE_PASS, PmConstants.GATE_CONDITIONAL_PASS);

    /** 评审类型（pm_project_gate_review.review_type 口径） */
    private static final Set<String> REVIEW_TYPES = Set.of("ENTRY", "EXIT", "ADHOC");
    private static final String DEFAULT_REVIEW_TYPE = "EXIT";

    private final PmProjectGateReviewMapper gateReviewMapper;
    private final PmProjectPhaseMapper phaseMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ISysDictTypeService dictTypeService;
    private final ObjectMapper objectMapper;

    public PmProjectGateReviewServiceImpl(PmProjectGateReviewMapper gateReviewMapper,
                                          PmProjectPhaseMapper phaseMapper,
                                          IPmProjectService projectService,
                                          BusinessNumberService businessNumberService,
                                          ISysDictTypeService dictTypeService,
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
    public IPage<PmProjectGateReview> pageReviews(Page<PmProjectGateReview> page, PmProjectGateReview query)
    {
        LambdaQueryWrapper<PmProjectGateReview> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectGateReview::getProjectId, query.getProjectId())
                    .eq(query.getPhaseId() != null, PmProjectGateReview::getPhaseId, query.getPhaseId())
                    .eq(query.getReviewerUserId() != null,
                            PmProjectGateReview::getReviewerUserId, query.getReviewerUserId())
                    .eq(StringUtils.hasText(query.getReviewType()),
                            PmProjectGateReview::getReviewType, query.getReviewType())
                    .eq(StringUtils.hasText(query.getReviewResult()),
                            PmProjectGateReview::getReviewResult, query.getReviewResult())
                    .like(StringUtils.hasText(query.getReviewNo()),
                            PmProjectGateReview::getReviewNo, query.getReviewNo());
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
                    wrapper.eq(PmProjectGateReview::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectGateReview::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectGateReview::getReviewedAt);
        return gateReviewMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectGateReview getReviewById(Long id)
    {
        PmProjectGateReview review = gateReviewMapper.selectById(id);
        if (review == null)
        {
            throw new ServiceException("阶段评审记录不存在或已删除");
        }
        return review;
    }

    @Override
    public List<PmProjectGateReview> listProjectReviews(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectGateReview> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectGateReview::getProjectId, projectId)
                .orderByDesc(PmProjectGateReview::getReviewedAt);
        return gateReviewMapper.selectList(wrapper);
    }

    @Override
    public List<PmProjectGateReview> listPhaseReviews(Long phaseId)
    {
        LambdaQueryWrapper<PmProjectGateReview> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectGateReview::getPhaseId, phaseId)
                .orderByDesc(PmProjectGateReview::getReviewedAt);
        return gateReviewMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitReview(PmGateReviewSaveDTO dto)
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
        PmProjectPhase phase = phaseMapper.selectById(dto.getPhaseId());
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

        PmProjectGateReview review = new PmProjectGateReview();
        review.setProjectId(dto.getProjectId());
        review.setPhaseId(dto.getPhaseId());
        review.setReviewNo(businessNumberService.generate(PmConstants.NUMBER_REVIEW, Map.of()));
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
        LambdaUpdateWrapper<PmProjectPhase> update = Wrappers.lambdaUpdate();
        update.set(PmProjectPhase::getGateResult, reviewResult)
                .set(PmProjectPhase::getAllowNextPhase, nextPhaseAllowed)
                .eq(PmProjectPhase::getId, dto.getPhaseId());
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
        List<SysDictData> dictData = dictTypeService.selectDictDataByType(dictType);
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
