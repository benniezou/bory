package com.bory.web.controller.pm.rd;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectRdProfile;
import com.bory.pm.domain.dto.PmBomLinkDTO;
import com.bory.pm.domain.dto.PmRdProfileSaveDTO;
import com.bory.pm.service.IPmRdService;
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
 * 研发扩展档与项目BOM关联Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/rd")
public class PmRdController extends BaseController
{
    private final IPmRdService rdService;

    public PmRdController(IPmRdService rdService)
    {
        this.rdService = rdService;
    }

    @PreAuthorize("@ss.hasPermi('pm:rd:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectRdProfile query)
    {
        return getDataTable(rdService.pageRdProfiles(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:rd:query')")
    @GetMapping("/{projectId}")
    public AjaxResult getInfo(@PathVariable Long projectId)
    {
        return success(rdService.getRdDetail(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:rd:add')")
    @Log(title = "研发扩展档", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmRdProfileSaveDTO dto)
    {
        Long id = rdService.createRdProfile(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:rd:edit')")
    @Log(title = "研发扩展档", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmRdProfileSaveDTO dto)
    {
        return toAjax(rdService.updateRdProfile(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:rd:remove')")
    @Log(title = "研发扩展档", businessType = BusinessType.DELETE)
    @DeleteMapping("/{projectId}")
    public AjaxResult remove(@PathVariable Long projectId)
    {
        return toAjax(rdService.deleteRdProfile(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:rd:bom')")
    @Log(title = "项目BOM关联", businessType = BusinessType.INSERT)
    @PostMapping("/bom/link")
    public AjaxResult linkBom(@Valid @RequestBody PmBomLinkDTO dto)
    {
        Long id = rdService.linkBom(dto);
        return AjaxResult.success("关联成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:rd:bom')")
    @Log(title = "项目BOM关联", businessType = BusinessType.DELETE)
    @DeleteMapping("/bom/{projectId}")
    public AjaxResult unlinkBom(@PathVariable Long projectId)
    {
        return toAjax(rdService.unlinkBom(projectId));
    }
}
