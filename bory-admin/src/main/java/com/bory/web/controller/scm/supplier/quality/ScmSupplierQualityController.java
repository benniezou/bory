package com.bory.web.controller.scm.supplier.quality;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos;
import com.bory.scm.supplier.quality.service.IScmSupplierQualityService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/scm/supplier/quality-issue")
public class ScmSupplierQualityController extends BaseController
{
    private final IScmSupplierQualityService qualityService;

    public ScmSupplierQualityController(IScmSupplierQualityService qualityService)
    {
        this.qualityService = qualityService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierQualityDtos.IssueQuery query)
    {
        return getDataTable(qualityService.pageIssues(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:query')")
    @GetMapping("/{issueId}")
    public AjaxResult get(@PathVariable Long issueId)
    {
        return success(qualityService.issueDetail(issueId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:create')")
    @RepeatSubmit(interval = 5000, message = "质量问题正在创建，请勿重复提交")
    @Log(title = "SCM供应商质量问题", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierQualityDtos.IssueCreateRequest request)
    {
        return success(qualityService.createIssue(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:create')")
    @RepeatSubmit(interval = 5000, message = "责任主体正在添加，请勿重复提交")
    @Log(title = "SCM质量问题责任关系", businessType = BusinessType.INSERT)
    @PostMapping("/{issueId}/responsibility")
    public AjaxResult addResponsibility(@PathVariable Long issueId,
            @Valid @RequestBody ScmSupplierQualityDtos.ResponsibilityRequest request)
    {
        return success(qualityService.addResponsibility(issueId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:response')")
    @RepeatSubmit(interval = 5000, message = "质量回复正在提交，请勿重复提交")
    @Log(title = "SCM供应商质量回复", businessType = BusinessType.INSERT)
    @PostMapping("/{issueId}/response")
    public AjaxResult addResponse(@PathVariable Long issueId,
            @Valid @RequestBody ScmSupplierQualityDtos.ResponseCreateRequest request)
    {
        return success(qualityService.submitResponse(issueId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:response:review')")
    @RepeatSubmit(interval = 5000, message = "质量回复正在审核，请勿重复提交")
    @Log(title = "SCM供应商质量回复", businessType = BusinessType.UPDATE)
    @PostMapping("/response/{responseId}/review")
    public AjaxResult reviewResponse(@PathVariable Long responseId,
            @Valid @RequestBody ScmSupplierQualityDtos.ResponseReviewRequest request)
    {
        return success(qualityService.reviewResponse(responseId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:action')")
    @RepeatSubmit(interval = 5000, message = "整改行动正在创建，请勿重复提交")
    @Log(title = "SCM供应商质量整改行动", businessType = BusinessType.INSERT)
    @PostMapping("/{issueId}/action")
    public AjaxResult addAction(@PathVariable Long issueId,
            @Valid @RequestBody ScmSupplierQualityDtos.ActionCreateRequest request)
    {
        return success(qualityService.createAction(issueId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:quality:action')")
    @RepeatSubmit(interval = 5000, message = "整改行动正在完成，请勿重复提交")
    @Log(title = "SCM供应商质量整改行动", businessType = BusinessType.UPDATE)
    @PostMapping("/action/{actionId}/complete")
    public AjaxResult completeAction(@PathVariable Long actionId,
            @RequestBody(required = false) Map<String, Object> body)
    {
        Long evidenceFileId = null;
        LocalDateTime actualFinishAt = null;
        if (body != null)
        {
            Object file = body.get("evidenceFileId");
            if (file instanceof Number n)
            {
                evidenceFileId = n.longValue();
            }
            Object finish = body.get("actualFinishAt");
            if (finish instanceof String s && !s.isBlank())
            {
                actualFinishAt = LocalDateTime.parse(s.trim());
            }
        }
        return success(qualityService.completeAction(actionId, evidenceFileId, actualFinishAt));
    }
}
