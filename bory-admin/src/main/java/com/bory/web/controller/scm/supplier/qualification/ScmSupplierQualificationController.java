package com.bory.web.controller.scm.supplier.qualification;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos;
import com.bory.scm.supplier.qualification.service.IScmSupplierQualificationRuleService;
import com.bory.scm.supplier.qualification.service.IScmSupplierQualificationService;
import com.bory.scm.supplier.qualification.service.IScmSupplierQualificationTypeService;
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
 * SCM G07 供应商资质管理接口。
 */
@RestController
@RequestMapping("/scm/supplier/qualification")
public class ScmSupplierQualificationController extends BaseController
{
    private final IScmSupplierQualificationTypeService typeService;
    private final IScmSupplierQualificationRuleService ruleService;
    private final IScmSupplierQualificationService qualificationService;

    public ScmSupplierQualificationController(IScmSupplierQualificationTypeService typeService,
            IScmSupplierQualificationRuleService ruleService,
            IScmSupplierQualificationService qualificationService)
    {
        this.typeService = typeService;
        this.ruleService = ruleService;
        this.qualificationService = qualificationService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:type:list')")
    @GetMapping("/type/list")
    public TableDataInfo listTypes(ScmSupplierQualificationDtos.TypeQuery query)
    {
        return getDataTable(typeService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:type:query')")
    @GetMapping("/type/{typeId}")
    public AjaxResult getType(@PathVariable Long typeId)
    {
        return success(typeService.detail(typeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:type:add')")
    @RepeatSubmit(interval = 5000, message = "资质类型正在保存，请勿重复提交")
    @Log(title = "SCM供应商资质类型", businessType = BusinessType.INSERT)
    @PostMapping("/type")
    public AjaxResult addType(@Valid @RequestBody ScmSupplierQualificationDtos.TypeSaveRequest request)
    {
        return success(typeService.create(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:type:edit')")
    @RepeatSubmit(interval = 5000, message = "资质类型正在保存，请勿重复提交")
    @Log(title = "SCM供应商资质类型", businessType = BusinessType.UPDATE)
    @PutMapping("/type/{typeId}")
    public AjaxResult editType(@PathVariable Long typeId,
            @Valid @RequestBody ScmSupplierQualificationDtos.TypeSaveRequest request)
    {
        return success(typeService.update(typeId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:type:enable')")
    @RepeatSubmit(interval = 5000, message = "资质类型正在启用，请勿重复提交")
    @Log(title = "SCM供应商资质类型", businessType = BusinessType.UPDATE)
    @PostMapping("/type/enable/{typeId}")
    public AjaxResult enableType(@PathVariable Long typeId)
    {
        return success(typeService.enable(typeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:type:disable')")
    @RepeatSubmit(interval = 5000, message = "资质类型正在停用，请勿重复提交")
    @Log(title = "SCM供应商资质类型", businessType = BusinessType.UPDATE)
    @PostMapping("/type/disable/{typeId}")
    public AjaxResult disableType(@PathVariable Long typeId)
    {
        return success(typeService.disable(typeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:rule:list')")
    @GetMapping("/rule/list")
    public TableDataInfo listRules(ScmSupplierQualificationDtos.RuleQuery query)
    {
        return getDataTable(ruleService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:rule:query')")
    @GetMapping("/rule/{ruleId}")
    public AjaxResult getRule(@PathVariable Long ruleId)
    {
        return success(ruleService.detail(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:rule:add')")
    @RepeatSubmit(interval = 5000, message = "资质规则正在保存，请勿重复提交")
    @Log(title = "SCM供应商资质规则", businessType = BusinessType.INSERT)
    @PostMapping("/rule")
    public AjaxResult addRule(@Valid @RequestBody ScmSupplierQualificationDtos.RuleSaveRequest request)
    {
        return success(ruleService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:rule:edit')")
    @RepeatSubmit(interval = 5000, message = "资质规则正在保存，请勿重复提交")
    @Log(title = "SCM供应商资质规则", businessType = BusinessType.UPDATE)
    @PutMapping("/rule/{ruleId}")
    public AjaxResult editRule(@PathVariable Long ruleId,
            @Valid @RequestBody ScmSupplierQualificationDtos.RuleSaveRequest request)
    {
        return success(ruleService.update(ruleId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:rule:enable')")
    @RepeatSubmit(interval = 5000, message = "资质规则正在启用，请勿重复提交")
    @Log(title = "SCM供应商资质规则", businessType = BusinessType.UPDATE)
    @PostMapping("/rule/enable/{ruleId}")
    public AjaxResult enableRule(@PathVariable Long ruleId)
    {
        return success(ruleService.activate(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:rule:disable')")
    @RepeatSubmit(interval = 5000, message = "资质规则正在停用，请勿重复提交")
    @Log(title = "SCM供应商资质规则", businessType = BusinessType.UPDATE)
    @PostMapping("/rule/disable/{ruleId}")
    public AjaxResult disableRule(@PathVariable Long ruleId)
    {
        return success(ruleService.deactivate(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierQualificationDtos.QualificationQuery query)
    {
        return getDataTable(qualificationService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:query')")
    @GetMapping("/{qualificationId}")
    public AjaxResult getInfo(@PathVariable Long qualificationId)
    {
        return success(qualificationService.detail(qualificationId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:query')")
    @GetMapping("/{qualificationId}/versions")
    public AjaxResult listVersions(@PathVariable Long qualificationId)
    {
        return success(qualificationService.listVersions(qualificationId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:query')")
    @GetMapping("/version/{versionId}")
    public AjaxResult getVersion(@PathVariable Long versionId)
    {
        return success(qualificationService.versionDetail(versionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:query')")
    @GetMapping("/version/{versionId}/reviews")
    public AjaxResult listReviews(@PathVariable Long versionId)
    {
        return success(qualificationService.listReviews(versionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:add')")
    @RepeatSubmit(interval = 5000, message = "资质档案正在保存，请勿重复提交")
    @Log(title = "SCM供应商资质档案", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ScmSupplierQualificationDtos.QualificationCreateRequest request)
    {
        return success(qualificationService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:add')")
    @RepeatSubmit(interval = 5000, message = "资质版本正在保存，请勿重复提交")
    @Log(title = "SCM供应商资质版本", businessType = BusinessType.INSERT)
    @PostMapping("/{qualificationId}/versions")
    public AjaxResult addVersion(@PathVariable Long qualificationId,
            @Valid @RequestBody ScmSupplierQualificationDtos.VersionSaveRequest request)
    {
        return success(qualificationService.createVersion(qualificationId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:edit')")
    @RepeatSubmit(interval = 5000, message = "资质版本正在保存，请勿重复提交")
    @Log(title = "SCM供应商资质版本", businessType = BusinessType.UPDATE)
    @PutMapping("/version/{versionId}")
    public AjaxResult editVersion(@PathVariable Long versionId,
            @Valid @RequestBody ScmSupplierQualificationDtos.VersionSaveRequest request)
    {
        return success(qualificationService.updateVersion(versionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:submit')")
    @RepeatSubmit(interval = 5000, message = "资质版本正在提交审核，请勿重复提交")
    @Log(title = "SCM供应商资质版本", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/submit")
    public AjaxResult submitVersion(@PathVariable Long versionId)
    {
        return success(qualificationService.submitVersion(versionId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:review')")
    @RepeatSubmit(interval = 5000, message = "资质版本正在审核，请勿重复提交")
    @Log(title = "SCM供应商资质版本", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/review")
    public AjaxResult reviewVersion(@PathVariable Long versionId,
            @Valid @RequestBody ScmSupplierQualificationDtos.ReviewRequest request)
    {
        return success(qualificationService.reviewVersion(versionId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:qualification:apply')")
    @RepeatSubmit(interval = 5000, message = "资质版本正在生效，请勿重复提交")
    @Log(title = "SCM供应商资质版本", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/activate")
    public AjaxResult activateVersion(@PathVariable Long versionId)
    {
        return success(qualificationService.activateVersion(versionId, getUserId()));
    }
}
