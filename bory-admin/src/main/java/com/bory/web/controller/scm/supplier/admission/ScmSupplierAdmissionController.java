package com.bory.web.controller.scm.supplier.admission;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos;
import com.bory.scm.supplier.admission.service.IScmSupplierAdmissionService;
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
 * SCM G04 供应商准入申请接口。
 */
@RestController
@RequestMapping("/scm/supplier/admission")
public class ScmSupplierAdmissionController extends BaseController
{
    private final IScmSupplierAdmissionService admissionService;

    public ScmSupplierAdmissionController(IScmSupplierAdmissionService admissionService)
    {
        this.admissionService = admissionService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierAdmissionDtos.AdmissionQuery query)
    {
        return getDataTable(admissionService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:query')")
    @GetMapping("/{admissionId}")
    public AjaxResult getInfo(@PathVariable Long admissionId)
    {
        return success(admissionService.detail(admissionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:query')")
    @GetMapping("/{admissionId}/reviews")
    public AjaxResult listReviews(@PathVariable Long admissionId)
    {
        return success(admissionService.listReviews(admissionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:add')")
    @RepeatSubmit(interval = 5000, message = "准入申请正在保存，请勿重复提交")
    @Log(title = "SCM供应商准入申请", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierAdmissionDtos.AdmissionSaveRequest request)
    {
        return success(admissionService.createInternal(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:edit')")
    @RepeatSubmit(interval = 5000, message = "准入申请正在保存，请勿重复提交")
    @Log(title = "SCM供应商准入申请", businessType = BusinessType.UPDATE)
    @PutMapping("/{admissionId}")
    public AjaxResult edit(@PathVariable Long admissionId,
            @Valid @RequestBody ScmSupplierAdmissionDtos.AdmissionSaveRequest request)
    {
        return success(admissionService.update(admissionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:submit')")
    @RepeatSubmit(interval = 5000, message = "准入申请正在提交，请勿重复提交")
    @Log(title = "SCM供应商准入申请", businessType = BusinessType.UPDATE)
    @PostMapping("/{admissionId}/submit")
    public AjaxResult submit(@PathVariable Long admissionId)
    {
        return success(admissionService.submit(admissionId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:withdraw')")
    @RepeatSubmit(interval = 5000, message = "准入申请正在撤回，请勿重复提交")
    @Log(title = "SCM供应商准入申请", businessType = BusinessType.UPDATE)
    @PostMapping("/{admissionId}/withdraw")
    public AjaxResult withdraw(@PathVariable Long admissionId,
            @Valid @RequestBody(required = false) ScmSupplierAdmissionDtos.AdmissionActionRequest request)
    {
        return success(admissionService.withdraw(admissionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:cancel')")
    @RepeatSubmit(interval = 5000, message = "准入申请正在取消，请勿重复提交")
    @Log(title = "SCM供应商准入申请", businessType = BusinessType.UPDATE)
    @PostMapping("/{admissionId}/cancel")
    public AjaxResult cancel(@PathVariable Long admissionId,
            @Valid @RequestBody(required = false) ScmSupplierAdmissionDtos.AdmissionActionRequest request)
    {
        return success(admissionService.cancel(admissionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:review')")
    @RepeatSubmit(interval = 5000, message = "准入申请正在审核，请勿重复提交")
    @Log(title = "SCM供应商准入申请", businessType = BusinessType.UPDATE)
    @PostMapping("/{admissionId}/review")
    public AjaxResult review(@PathVariable Long admissionId,
            @Valid @RequestBody ScmSupplierAdmissionDtos.ReviewRequest request)
    {
        return success(admissionService.review(admissionId, request, getUserId(),
                getLoginUser().getPermissions()));
    }
}
