package com.bory.web.controller.fms.gl;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.dto.CloseRequest;
import com.bory.fms.service.IFmCarryForwardService;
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
    private final IFmCarryForwardService carryForwardService;

    public FmCloseController(IFmCloseService closeService, IFmCarryForwardService carryForwardService)
    {
        this.closeService = closeService;
        this.carryForwardService = carryForwardService;
    }

    @PreAuthorize("@ss.hasPermi('fms:close:precheck')")
    @GetMapping("/precheck/{periodId}")
    public AjaxResult precheck(@PathVariable Long periodId)
    {
        return success(closeService.precheck(periodId));
    }

    @PreAuthorize("@ss.hasPermi('fms:close:execute')")
    @Log(title = "期间结账", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "结账正在执行，请勿重复提交")
    @PostMapping("/execute")
    public AjaxResult execute(@Valid @RequestBody CloseRequest request)
    {
        closeService.close(request.getPeriodId(), request.getReason());
        return success();
    }

    /** 期末结转：损益余额结转至本年利润并直接过账；复用执行结账权限 */
    @PreAuthorize("@ss.hasPermi('fms:close:execute')")
    @Log(title = "期末结转", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "期末结转正在处理，请勿重复提交")
    @PostMapping("/carry-forward/{periodId}")
    public AjaxResult carryForward(@PathVariable Long periodId)
    {
        return success(carryForwardService.carryForward(periodId));
    }

    @PreAuthorize("@ss.hasPermi('fms:close:reopen')")
    @Log(title = "期间反结账", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "反结账正在处理，请勿重复提交")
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
