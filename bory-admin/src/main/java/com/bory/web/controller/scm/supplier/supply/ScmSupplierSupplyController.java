package com.bory.web.controller.scm.supplier.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos;
import com.bory.scm.supplier.supply.service.IScmSupplierMaterialService;
import com.bory.scm.supplier.supply.service.IScmSupplierSupplyService;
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
 * SCM G08 供应商物料合作及供货资格接口。
 */
@RestController
@RequestMapping("/scm/supplier/supply")
public class ScmSupplierSupplyController extends BaseController
{
    private final IScmSupplierMaterialService materialService;
    private final IScmSupplierSupplyService supplyService;

    public ScmSupplierSupplyController(IScmSupplierMaterialService materialService,
            IScmSupplierSupplyService supplyService)
    {
        this.materialService = materialService;
        this.supplyService = supplyService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:material:list')")
    @GetMapping("/material/list")
    public TableDataInfo listMaterials(ScmSupplierSupplyDtos.MaterialQuery query)
    {
        return getDataTable(materialService.pageMaterials(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:material:query')")
    @GetMapping("/material/{materialId}")
    public AjaxResult getMaterial(@PathVariable Long materialId)
    {
        return success(materialService.materialDetail(materialId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:material:add')")
    @RepeatSubmit(interval = 5000, message = "供应商物料合作正在保存，请勿重复提交")
    @Log(title = "SCM供应商物料合作", businessType = BusinessType.INSERT)
    @PostMapping("/material")
    public AjaxResult addMaterial(
            @Valid @RequestBody ScmSupplierSupplyDtos.MaterialSaveRequest request)
    {
        return success(materialService.createMaterial(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:material:edit')")
    @RepeatSubmit(interval = 5000, message = "供应商物料合作正在保存，请勿重复提交")
    @Log(title = "SCM供应商物料合作", businessType = BusinessType.UPDATE)
    @PutMapping("/material/{materialId}")
    public AjaxResult editMaterial(@PathVariable Long materialId,
            @Valid @RequestBody ScmSupplierSupplyDtos.MaterialUpdateRequest request)
    {
        return success(materialService.updateMaterial(materialId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:material:activate')")
    @RepeatSubmit(interval = 5000, message = "供应商物料合作正在启用，请勿重复提交")
    @Log(title = "SCM供应商物料合作", businessType = BusinessType.UPDATE)
    @PostMapping("/material/{materialId}/activate")
    public AjaxResult activateMaterial(@PathVariable Long materialId)
    {
        return success(materialService.activateMaterial(materialId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:material:suspend')")
    @RepeatSubmit(interval = 5000, message = "供应商物料合作正在暂停，请勿重复提交")
    @Log(title = "SCM供应商物料合作", businessType = BusinessType.UPDATE)
    @PostMapping("/material/{materialId}/suspend")
    public AjaxResult suspendMaterial(@PathVariable Long materialId)
    {
        return success(materialService.suspendMaterial(materialId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:material:terminate')")
    @RepeatSubmit(interval = 5000, message = "供应商物料合作正在终止，请勿重复提交")
    @Log(title = "SCM供应商物料合作", businessType = BusinessType.UPDATE)
    @PostMapping("/material/{materialId}/terminate")
    public AjaxResult terminateMaterial(@PathVariable Long materialId)
    {
        return success(materialService.terminateMaterial(materialId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:list')")
    @GetMapping("/list")
    public TableDataInfo listQualifications(ScmSupplierSupplyDtos.QualificationQuery query)
    {
        return getDataTable(supplyService.pageQualifications(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:query')")
    @GetMapping("/{qualificationId}")
    public AjaxResult getQualification(@PathVariable Long qualificationId)
    {
        return success(supplyService.qualificationDetail(qualificationId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:query')")
    @GetMapping("/{qualificationId}/versions")
    public AjaxResult listVersions(@PathVariable Long qualificationId)
    {
        return success(supplyService.listVersions(qualificationId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:query')")
    @GetMapping("/version/{versionId}")
    public AjaxResult getVersion(@PathVariable Long versionId)
    {
        return success(supplyService.versionDetail(versionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:query')")
    @GetMapping("/version/{versionId}/reviews")
    public AjaxResult listVersionReviews(@PathVariable Long versionId)
    {
        return success(supplyService.listVersionReviews(versionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply:list')")
    @GetMapping("/apply/list")
    public TableDataInfo listApplies(ScmSupplierSupplyDtos.ApplyQuery query)
    {
        return getDataTable(supplyService.pageApplies(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply:query')")
    @GetMapping("/apply/{applyId}")
    public AjaxResult getApply(@PathVariable Long applyId)
    {
        return success(supplyService.applyDetail(applyId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply:query')")
    @GetMapping("/apply/{applyId}/reviews")
    public AjaxResult listApplyReviews(@PathVariable Long applyId)
    {
        return success(supplyService.listApplyReviews(applyId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply:add')")
    @RepeatSubmit(interval = 5000, message = "供货资格申请正在保存，请勿重复提交")
    @Log(title = "SCM供货资格申请", businessType = BusinessType.INSERT)
    @PostMapping("/apply")
    public AjaxResult addApply(
            @Valid @RequestBody ScmSupplierSupplyDtos.ApplySaveRequest request)
    {
        return success(supplyService.createApply(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply:edit')")
    @RepeatSubmit(interval = 5000, message = "供货资格申请正在保存，请勿重复提交")
    @Log(title = "SCM供货资格申请", businessType = BusinessType.UPDATE)
    @PutMapping("/apply/{applyId}")
    public AjaxResult editApply(@PathVariable Long applyId,
            @Valid @RequestBody ScmSupplierSupplyDtos.ApplySaveRequest request)
    {
        return success(supplyService.updateApply(applyId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply:submit')")
    @RepeatSubmit(interval = 5000, message = "供货资格申请正在提交，请勿重复提交")
    @Log(title = "SCM供货资格申请", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{applyId}/submit")
    public AjaxResult submitApply(@PathVariable Long applyId)
    {
        return success(supplyService.submitApply(applyId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply:cancel')")
    @RepeatSubmit(interval = 5000, message = "供货资格申请正在取消，请勿重复提交")
    @Log(title = "SCM供货资格申请", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{applyId}/cancel")
    public AjaxResult cancelApply(@PathVariable Long applyId)
    {
        return success(supplyService.cancelApply(applyId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:review')")
    @RepeatSubmit(interval = 5000, message = "供货资格申请正在审核，请勿重复提交")
    @Log(title = "SCM供货资格申请", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{applyId}/review")
    public AjaxResult reviewApply(@PathVariable Long applyId,
            @Valid @RequestBody ScmSupplierSupplyDtos.ReviewRequest request)
    {
        return success(supplyService.reviewApply(applyId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:supply:apply')")
    @RepeatSubmit(interval = 5000, message = "供货资格申请正在生效，请勿重复提交")
    @Log(title = "SCM供货资格申请", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{applyId}/activate")
    public AjaxResult activateApply(@PathVariable Long applyId)
    {
        return success(supplyService.activateApply(applyId, getUserId()));
    }
}
