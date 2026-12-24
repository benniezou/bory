package com.bory.web.controller.qms.inspection;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.inspection.domain.dto.PlanSaveDTO;
import com.bory.qms.inspection.domain.InspectionPlan;
import com.bory.qms.inspection.service.IInspectionPlanService;

import jakarta.validation.Valid;

/**
 * 检验方案Controller（版本化；发布后不可变）
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/plan")
public class PlanController extends BaseController
{
    @Autowired
    private IInspectionPlanService planService;

    @PreAuthorize("@ss.hasPermi('qms:plan:list')")
    @GetMapping("/list")
    public TableDataInfo list(InspectionPlan query)
    {
        return getDataTable(planService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(planService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:query')")
    @GetMapping("/{id}/items")
    public AjaxResult items(@PathVariable Long id)
    {
        return success(planService.selectItems(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:query')")
    @GetMapping("/{id}/scopes")
    public AjaxResult scopes(@PathVariable Long id)
    {
        return success(planService.selectScopes(id));
    }

    /**
     * 按业务对象匹配适用方案（任务创建前预检）
     */
    @PreAuthorize("@ss.hasPermi('qms:plan:query')")
    @GetMapping("/applicable")
    public AjaxResult applicable(@RequestParam String inspectionType,
            @RequestParam(required = false) Long materialId,
            @RequestParam(required = false) Long processId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long equipmentId)
    {
        return success(planService.findApplicablePlan(inspectionType, materialId, null, processId,
                supplierId, equipmentId));
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:add')")
    @Log(title = "检验方案", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PlanSaveDTO dto)
    {
        return success(planService.create(dto.getPlan(), dto.getScopes(), dto.getItems(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:edit')")
    @Log(title = "检验方案", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody PlanSaveDTO dto)
    {
        dto.getPlan().setId(id);
        planService.update(dto.getPlan(), dto.getScopes(), dto.getItems(), getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:remove')")
    @Log(title = "检验方案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        planService.delete(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:publish')")
    @Log(title = "检验方案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/publish")
    public AjaxResult publish(@PathVariable Long id)
    {
        planService.publish(id, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:edit')")
    @Log(title = "检验方案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/obsolete")
    public AjaxResult obsolete(@PathVariable Long id)
    {
        planService.obsolete(id, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:plan:edit')")
    @Log(title = "检验方案", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/new-version")
    public AjaxResult newVersion(@PathVariable Long id)
    {
        return success(planService.createNewVersion(id, getUserId()));
    }
}
