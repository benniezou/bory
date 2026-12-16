package com.bory.web.controller.pm.delivery;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.dto.PmQaLinkSaveDTO;
import com.bory.pm.service.IPmQaLinkService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 试制品质检验批次关联Controller（复用 pm:prototype:* 权限，无独立 pm:qa 权限）
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/prototype")
public class PmPrototypeQaController extends BaseController
{
    private final IPmQaLinkService qaLinkService;

    public PmPrototypeQaController(IPmQaLinkService qaLinkService)
    {
        this.qaLinkService = qaLinkService;
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:query')")
    @GetMapping("/qa")
    public AjaxResult list(@RequestParam Long projectId,
                           @RequestParam(required = false) Long prototypeId)
    {
        return success(qaLinkService.listQaLinks(projectId, prototypeId));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:add')")
    @Log(title = "试制品质关联", businessType = BusinessType.INSERT)
    @PostMapping("/qa")
    public AjaxResult add(@Valid @RequestBody PmQaLinkSaveDTO dto)
    {
        Long id = qaLinkService.linkQa(dto);
        return AjaxResult.success("关联成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:prototype:remove')")
    @Log(title = "试制品质关联", businessType = BusinessType.DELETE)
    @DeleteMapping("/qa/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        return toAjax(qaLinkService.unlinkQa(id));
    }
}
