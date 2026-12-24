package com.bory.web.controller.scm.supplier.admission;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos;
import com.bory.scm.supplier.admission.service.IScmSupplierAdmissionRuleService;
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
 * SCM G04 供应商准入规则接口。
 */
@RestController
@RequestMapping("/scm/supplier/admission/rule")
public class ScmSupplierAdmissionRuleController extends BaseController
{
    private final IScmSupplierAdmissionRuleService ruleService;

    public ScmSupplierAdmissionRuleController(IScmSupplierAdmissionRuleService ruleService)
    {
        this.ruleService = ruleService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:rule:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierAdmissionDtos.RuleQuery query)
    {
        return getDataTable(ruleService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:rule:query')")
    @GetMapping("/{ruleId}")
    public AjaxResult getInfo(@PathVariable Long ruleId)
    {
        return success(ruleService.detail(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:rule:add')")
    @RepeatSubmit(interval = 5000, message = "准入规则正在保存，请勿重复提交")
    @Log(title = "SCM供应商准入规则", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierAdmissionDtos.RuleSaveRequest request)
    {
        return success(ruleService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:rule:edit')")
    @RepeatSubmit(interval = 5000, message = "准入规则正在保存，请勿重复提交")
    @Log(title = "SCM供应商准入规则", businessType = BusinessType.UPDATE)
    @PutMapping("/{ruleId}")
    public AjaxResult edit(@PathVariable Long ruleId,
            @Valid @RequestBody ScmSupplierAdmissionDtos.RuleSaveRequest request)
    {
        return success(ruleService.update(ruleId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:rule:enable')")
    @RepeatSubmit(interval = 5000, message = "准入规则正在启用，请勿重复提交")
    @Log(title = "SCM供应商准入规则", businessType = BusinessType.UPDATE)
    @PostMapping("/enable/{ruleId}")
    public AjaxResult enable(@PathVariable Long ruleId)
    {
        return success(ruleService.activate(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:admission:rule:disable')")
    @RepeatSubmit(interval = 5000, message = "准入规则正在停用，请勿重复提交")
    @Log(title = "SCM供应商准入规则", businessType = BusinessType.UPDATE)
    @PostMapping("/disable/{ruleId}")
    public AjaxResult disable(@PathVariable Long ruleId)
    {
        return success(ruleService.deactivate(ruleId));
    }
}
