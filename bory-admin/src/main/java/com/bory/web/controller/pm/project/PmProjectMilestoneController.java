package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectMilestone;
import com.bory.pm.domain.dto.PmMilestoneSaveDTO;
import com.bory.pm.domain.dto.PmMilestoneStatusDTO;
import com.bory.pm.service.IPmProjectMilestoneService;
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
 * 项目里程碑Controller
 * <p>
 * 库内没有 pm:milestone:* 权限种子，按裁定复用项目查询/编辑权限。
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/milestone")
public class PmProjectMilestoneController extends BaseController
{
    private final IPmProjectMilestoneService milestoneService;

    public PmProjectMilestoneController(IPmProjectMilestoneService milestoneService)
    {
        this.milestoneService = milestoneService;
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectMilestone query)
    {
        return getDataTable(milestoneService.pageMilestones(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId)
    {
        return success(milestoneService.listProjectMilestones(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(milestoneService.getMilestoneById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目里程碑", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmMilestoneSaveDTO dto)
    {
        Long id = milestoneService.createMilestone(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目里程碑", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmMilestoneSaveDTO dto)
    {
        return toAjax(milestoneService.updateMilestone(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目里程碑", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(milestoneService.deleteMilestones(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目里程碑", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id, @Valid @RequestBody PmMilestoneStatusDTO dto)
    {
        return toAjax(milestoneService.changeStatus(id, dto));
    }
}
