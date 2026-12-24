package com.bory.web.controller.scm.supplier.change;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.change.dto.ScmSupplierChangeDtos;
import com.bory.scm.supplier.change.service.IScmSupplierChangeService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SCM G05 供应商档案变更接口。
 */
@RestController
@RequestMapping("/scm/supplier/change")
public class ScmSupplierChangeController extends BaseController
{
    private final IScmSupplierChangeService changeService;

    public ScmSupplierChangeController(IScmSupplierChangeService changeService)
    {
        this.changeService = changeService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierChangeDtos.ChangeQuery query)
    {
        return getDataTable(changeService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:query')")
    @GetMapping("/{changeId}")
    public AjaxResult getInfo(@PathVariable Long changeId)
    {
        return success(changeService.detail(changeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:query')")
    @GetMapping("/{changeId}/reviews")
    public AjaxResult listReviews(@PathVariable Long changeId)
    {
        return success(changeService.listReviews(changeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:add')")
    @RepeatSubmit(interval = 5000, message = "变更申请正在保存，请勿重复提交")
    @Log(title = "SCM供应商档案变更", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierChangeDtos.ChangeSaveRequest request)
    {
        return success(changeService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:edit')")
    @RepeatSubmit(interval = 5000, message = "变更申请正在保存，请勿重复提交")
    @Log(title = "SCM供应商档案变更", businessType = BusinessType.UPDATE)
    @PutMapping("/{changeId}")
    public AjaxResult edit(@PathVariable Long changeId,
            @Valid @RequestBody ScmSupplierChangeDtos.ChangeSaveRequest request)
    {
        return success(changeService.update(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:submit')")
    @RepeatSubmit(interval = 5000, message = "变更申请正在提交，请勿重复提交")
    @Log(title = "SCM供应商档案变更", businessType = BusinessType.UPDATE)
    @PostMapping("/{changeId}/submit")
    public AjaxResult submit(@PathVariable Long changeId)
    {
        return success(changeService.submit(changeId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:cancel')")
    @RepeatSubmit(interval = 5000, message = "变更申请正在取消，请勿重复提交")
    @Log(title = "SCM供应商档案变更", businessType = BusinessType.UPDATE)
    @PostMapping("/{changeId}/cancel")
    public AjaxResult cancel(@PathVariable Long changeId,
            @Valid @RequestBody(required = false) ScmSupplierChangeDtos.ChangeActionRequest request)
    {
        return success(changeService.cancel(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:review')")
    @RepeatSubmit(interval = 5000, message = "变更申请正在审核，请勿重复提交")
    @Log(title = "SCM供应商档案变更", businessType = BusinessType.UPDATE)
    @PostMapping("/{changeId}/review")
    public AjaxResult review(@PathVariable Long changeId,
            @Valid @RequestBody ScmSupplierChangeDtos.ChangeReviewRequest request)
    {
        return success(changeService.review(changeId, request, getUserId(),
                getLoginUser().getPermissions()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:change:apply')")
    @RepeatSubmit(interval = 5000, message = "变更申请正在生效，请勿重复提交")
    @Log(title = "SCM供应商档案变更", businessType = BusinessType.UPDATE)
    @PostMapping("/{changeId}/apply")
    public AjaxResult apply(@PathVariable Long changeId)
    {
        return success(changeService.apply(changeId, getUserId()));
    }
}
