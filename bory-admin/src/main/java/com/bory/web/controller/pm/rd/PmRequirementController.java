package com.bory.web.controller.pm.rd;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectRequirement;
import com.bory.pm.domain.dto.PmRequirementReviseDTO;
import com.bory.pm.domain.dto.PmRequirementSaveDTO;
import com.bory.pm.service.IPmRequirementService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目需求Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/requirement")
public class PmRequirementController extends BaseController
{
    private final IPmRequirementService requirementService;

    public PmRequirementController(IPmRequirementService requirementService)
    {
        this.requirementService = requirementService;
    }

    @PreAuthorize("@ss.hasPermi('pm:requirement:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectRequirement query)
    {
        return getDataTable(requirementService.pageRequirements(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:requirement:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(requirementService.getRequirementDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:requirement:add')")
    @Log(title = "项目需求", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmRequirementSaveDTO dto)
    {
        Long id = requirementService.createRequirement(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:requirement:add')")
    @Log(title = "项目需求修订", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/revise")
    public AjaxResult revise(@PathVariable Long id, @Valid @RequestBody PmRequirementReviseDTO dto)
    {
        Long newId = requirementService.reviseRequirement(id, dto);
        return AjaxResult.success("修订成功", String.valueOf(newId));
    }

    @PreAuthorize("@ss.hasPermi('pm:requirement:edit')")
    @Log(title = "项目需求", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmRequirementSaveDTO dto)
    {
        return toAjax(requirementService.updateRequirement(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:requirement:remove')")
    @Log(title = "项目需求", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(requirementService.deleteRequirements(ids));
    }
}
