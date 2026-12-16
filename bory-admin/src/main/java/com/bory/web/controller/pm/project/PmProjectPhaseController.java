package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmPhaseGateDTO;
import com.bory.pm.domain.dto.PmPhaseSaveDTO;
import com.bory.pm.service.IPmProjectPhaseService;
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
 * 项目阶段Controller
 * <p>
 * 库内没有 pm:phase:* 权限种子，按裁定复用项目查询/编辑权限。
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/phase")
public class PmProjectPhaseController extends BaseController
{
    private final IPmProjectPhaseService phaseService;

    public PmProjectPhaseController(IPmProjectPhaseService phaseService)
    {
        this.phaseService = phaseService;
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectPhase query)
    {
        return getDataTable(phaseService.pagePhases(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId)
    {
        return success(phaseService.listProjectPhases(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(phaseService.getPhaseById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目阶段", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmPhaseSaveDTO dto)
    {
        Long id = phaseService.createPhase(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目阶段", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmPhaseSaveDTO dto)
    {
        return toAjax(phaseService.updatePhase(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目阶段", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(phaseService.deletePhases(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目阶段", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable Long id)
    {
        return toAjax(phaseService.startPhase(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目阶段", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable Long id)
    {
        return toAjax(phaseService.completePhase(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "阶段评审结果", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/gate")
    public AjaxResult updateGate(@PathVariable Long id, @Valid @RequestBody PmPhaseGateDTO dto)
    {
        return toAjax(phaseService.updateGateResult(id, dto));
    }
}
