package com.bory.web.controller.fms.gl;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.dto.CloseRequest;
import com.bory.fms.service.IFmCloseService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 期间结账 */
@RestController
@RequestMapping("/fms/gl/close")
public class FmCloseController extends BaseController
{
    private final IFmCloseService closeService;

    public FmCloseController(IFmCloseService closeService)
    {
        this.closeService = closeService;
    }

    @PreAuthorize("@ss.hasPermi('fms:close:precheck')")
    @GetMapping("/precheck/{periodId}")
    public AjaxResult precheck(@PathVariable Long periodId)
    {
        return success(closeService.precheck(periodId));
    }

    @PreAuthorize("@ss.hasPermi('fms:close:execute')")
    @Log(title = "期间结账", businessType = BusinessType.UPDATE)
    @PostMapping("/execute")
    public AjaxResult execute(@Valid @RequestBody CloseRequest request)
    {
        closeService.close(request.getPeriodId(), request.getReason());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:close:reopen')")
    @Log(title = "期间反结账", businessType = BusinessType.UPDATE)
    @PostMapping("/reopen")
    public AjaxResult reopen(@Valid @RequestBody CloseRequest request)
    {
        closeService.reopen(request.getPeriodId(), request.getReason());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:close:list')")
    @GetMapping("/logs")
    public AjaxResult logs(@RequestParam(required = false) Long periodId)
    {
        return success(closeService.selectLogs(periodId));
    }
}
