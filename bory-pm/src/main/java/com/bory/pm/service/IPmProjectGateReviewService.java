package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectGateReview;
import com.bory.pm.domain.dto.PmGateReviewSaveDTO;
import java.util.List;

/**
 * 项目阶段评审服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectGateReviewService
{
    IPage<PmProjectGateReview> pageReviews(Page<PmProjectGateReview> page, PmProjectGateReview query);

    PmProjectGateReview getReviewById(Long id);

    List<PmProjectGateReview> listProjectReviews(Long projectId);

    List<PmProjectGateReview> listPhaseReviews(Long phaseId);

    /** 提交评审：PM_REVIEW 取号，评审结果校验字典并回写阶段 gate_result / allow_next_phase */
    Long submitReview(PmGateReviewSaveDTO dto);
}
