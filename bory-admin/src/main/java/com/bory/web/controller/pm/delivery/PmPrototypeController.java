package com.bory.web.controller.pm.delivery;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectPrototype;
import com.bory.pm.domain.dto.PmPrototypeSaveDTO;
import com.bory.pm.domain.dto.PmPrototypeTestStatusDTO;
import com.bory.pm.service.IPmPrototypeService;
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
 * 项目样品试制Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/prototype")
public class PmPrototypeController extends BaseController
{
    private final IPmPrototypeService prototypeService;

    public PmPrototypeController(IPmPrototypeService prototypeService)
    {
        this.prototypeService = prototypeService;
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectPrototype query)
    {
        return getDataTable(prototypeService.pagePrototypes(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId)
    {
        return success(prototypeService.listProjectPrototypes(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(prototypeService.getPrototype(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:add')")
    @Log(title = "样品试制", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PmPrototypeSaveDTO dto)
    {
        Long id = prototypeService.createPrototype(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:edit')")
    @Log(title = "样品试制", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PmPrototypeSaveDTO dto)
    {
        return toAjax(prototypeService.updatePrototype(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:remove')")
    @Log(title = "样品试制", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(prototypeService.deletePrototypes(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:edit')")
    @Log(title = "试制测试状态", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/test-status")
    public AjaxResult updateTestStatus(@PathVariable Long id, @Valid @RequestBody PmPrototypeTestStatusDTO dto)
    {
        return toAjax(prototypeService.updateTestStatus(id, dto));
    }
}
