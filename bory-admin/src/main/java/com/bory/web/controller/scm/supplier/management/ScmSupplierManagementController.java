package com.bory.web.controller.scm.supplier.management;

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
import com.bory.scm.supplier.management.dto.ScmSupplierManagementDtos;
import com.bory.scm.supplier.management.service.IScmSupplierManagementService;

import jakarta.validation.Valid;

/**
 * SCM G11 供应商管理等级与标签接口。
 */
@RestController
@RequestMapping("/scm/supplier/management")
public class ScmSupplierManagementController extends BaseController
{
    private final IScmSupplierManagementService managementService;

    public ScmSupplierManagementController(IScmSupplierManagementService managementService)
    {
        this.managementService = managementService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:level:list')")
    @GetMapping("/level/list")
    public TableDataInfo listLevels(ScmSupplierManagementDtos.LevelQuery query)
    {
        return getDataTable(managementService.pageLevels(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:level:query')")
    @GetMapping("/level/{levelId}")
    public AjaxResult getLevel(@PathVariable Long levelId)
    {
        return success(managementService.levelDetail(levelId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:tag:list')")
    @GetMapping("/tag/list")
    public TableDataInfo listTags(ScmSupplierManagementDtos.TagQuery query)
    {
        return getDataTable(managementService.pageTags(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:tag:add')")
    @RepeatSubmit(interval = 5000, message = "供应商标签正在保存，请勿重复提交")
    @Log(title = "SCM供应商管理标签", businessType = BusinessType.INSERT)
    @PostMapping("/tag")
    public AjaxResult addTag(@Valid @RequestBody ScmSupplierManagementDtos.TagCreateRequest request)
    {
        return success(managementService.createTag(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:tag:assign')")
    @RepeatSubmit(interval = 5000, message = "供应商标签正在分配，请勿重复提交")
    @Log(title = "SCM供应商管理标签", businessType = BusinessType.INSERT)
    @PostMapping("/tag/assign")
    public AjaxResult assignTag(@Valid @RequestBody ScmSupplierManagementDtos.TagAssignRequest request)
    {
        return success(managementService.assignTag(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:tag:relation:list')")
    @GetMapping("/tag/relation/list")
    public TableDataInfo listTagRelations(ScmSupplierManagementDtos.TagRelQuery query)
    {
        return getDataTable(managementService.pageTagRelations(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:tag:relation:end')")
    @RepeatSubmit(interval = 5000, message = "供应商标签关系正在结束，请勿重复提交")
    @Log(title = "SCM供应商管理标签", businessType = BusinessType.UPDATE)
    @PostMapping("/tag/relation/{relId}/end")
    public AjaxResult endTagRelation(@PathVariable Long relId)
    {
        return success(managementService.endTagRelation(relId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:change:list')")
    @GetMapping("/change/list")
    public TableDataInfo listLevelChanges(ScmSupplierManagementDtos.LevelChangeQuery query)
    {
        return getDataTable(managementService.pageLevelChanges(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:change:query')")
    @GetMapping("/change/{changeId}")
    public AjaxResult getLevelChange(@PathVariable Long changeId)
    {
        return success(managementService.levelChangeDetail(changeId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:change:add')")
    @RepeatSubmit(interval = 5000, message = "供应商管理等级变更正在保存，请勿重复提交")
    @Log(title = "SCM供应商管理等级", businessType = BusinessType.INSERT)
    @PostMapping("/change")
    public AjaxResult addLevelChange(
            @Valid @RequestBody ScmSupplierManagementDtos.LevelChangeRequest request)
    {
        return success(managementService.createLevelChange(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:change:approve')")
    @RepeatSubmit(interval = 5000, message = "供应商管理等级变更正在审批，请勿重复提交")
    @Log(title = "SCM供应商管理等级", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/approve")
    public AjaxResult approveLevelChange(@PathVariable Long changeId)
    {
        return success(managementService.approveLevelChange(changeId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:management:change:reject')")
    @RepeatSubmit(interval = 5000, message = "供应商管理等级变更正在驳回，请勿重复提交")
    @Log(title = "SCM供应商管理等级", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/reject")
    public AjaxResult rejectLevelChange(@PathVariable Long changeId)
    {
        return success(managementService.rejectLevelChange(changeId, getUserId()));
    }
}
