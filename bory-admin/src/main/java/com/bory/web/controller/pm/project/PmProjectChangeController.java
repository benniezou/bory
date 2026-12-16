package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectChange;
import com.bory.pm.domain.dto.PmChangeSaveDTO;
import com.bory.pm.domain.dto.PmChangeStatusDTO;
import com.bory.pm.service.IPmProjectChangeService;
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
 * 项目变更Controller
 * <p>
 * 库内没有 pm:change:* 权限种子，按裁定复用项目查询/编辑权限。
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/change")
public class PmProjectChangeController extends BaseController
{
    private final IPmProjectChangeService changeService;

    public PmProjectChangeController(IPmProjectChangeService changeService)
    {
        this.changeService = changeService;
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectChange query)
    {
        return getDataTable(changeService.pageChanges(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId)
    {
        return success(changeService.listProjectChanges(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(changeService.getChangeById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目变更", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmChangeSaveDTO dto)
    {
        Long id = changeService.createChange(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目变更", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmChangeSaveDTO dto)
    {
        return toAjax(changeService.updateChange(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目变更", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(changeService.deleteChanges(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目变更审批", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id, @Valid @RequestBody PmChangeStatusDTO dto)
    {
        return toAjax(changeService.changeStatus(id, dto));
    }
}
