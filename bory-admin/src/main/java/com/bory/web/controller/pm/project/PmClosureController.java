package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectClosure;
import com.bory.pm.domain.dto.PmClosureReopenDTO;
import com.bory.pm.domain.dto.PmClosureSaveDTO;
import com.bory.pm.service.IPmClosureService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目结项Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/closure")
public class PmClosureController extends BaseController
{
    private final IPmClosureService closureService;

    public PmClosureController(IPmClosureService closureService)
    {
        this.closureService = closureService;
    }

    @PreAuthorize("@ss.hasPermi('pm:closure:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectClosure query)
    {
        return getDataTable(closureService.pageClosures(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:closure:query')")
    @GetMapping("/latest/{projectId}")
    public AjaxResult latest(@PathVariable Long projectId)
    {
        return success(closureService.getLatestClosure(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:closure:check')")
    @GetMapping("/check/{projectId}")
    public AjaxResult check(@PathVariable Long projectId)
    {
        return success(closureService.check(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:closure:close')")
    @Log(title = "项目结项", businessType = BusinessType.UPDATE)
    @PostMapping("/close/{projectId}")
    public AjaxResult close(@PathVariable Long projectId, @RequestBody(required = false) PmClosureSaveDTO dto)
    {
        PmProjectClosure record = closureService.close(projectId, dto);
        return AjaxResult.success("结项成功", String.valueOf(record.getId()));
    }

    @PreAuthorize("@ss.hasPermi('pm:closure:reopen')")
    @Log(title = "项目重开", businessType = BusinessType.UPDATE)
    @PostMapping("/reopen/{projectId}")
    public AjaxResult reopen(@PathVariable Long projectId, @Valid @RequestBody PmClosureReopenDTO dto)
    {
        return toAjax(closureService.reopen(projectId, dto == null ? null : dto.getReason()));
    }
}
