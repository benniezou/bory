package com.bory.scm.supplier.quality.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssue;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ActionCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.IssueCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.IssueQuery;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponsibilityRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponseCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponseReviewRequest;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ActionVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.IssueDetailVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.IssueVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ResponsibilityVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ResponseVO;

import java.time.LocalDateTime;

public interface IScmSupplierQualityService
{
    IPage<IssueVO> pageIssues(Page<ScmSupplierQualityIssue> page, IssueQuery query);

    IssueDetailVO issueDetail(Long issueId);

    IssueVO createIssue(IssueCreateRequest request);

    ResponsibilityVO addResponsibility(Long issueId, ResponsibilityRequest request);

    ResponseVO submitResponse(Long issueId, ResponseCreateRequest request);

    ResponseVO reviewResponse(Long responseId, ResponseReviewRequest request, Long reviewerId);

    ActionVO createAction(Long issueId, ActionCreateRequest request);

    ActionVO completeAction(Long actionId, Long evidenceFileId, LocalDateTime actualFinishAt);
}
