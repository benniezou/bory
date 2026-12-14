package com.bory.web.controller.fms.gl;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.fms.service.IFmBalanceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 科目余额 */
@RestController
@RequestMapping("/fms/gl/balance")
public class FmBalanceController extends BaseController
{
    private final IFmBalanceService balanceService;

    public FmBalanceController(IFmBalanceService balanceService)
    {
        this.balanceService = balanceService;
    }

    @PreAuthorize("@ss.hasPermi('fms:balance:list')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam Long periodId,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) String currencyCode,
            @RequestParam(defaultValue = "true") boolean onlyNonZero)
    {
        return success(balanceService.selectView(periodId, subjectId, currencyCode, onlyNonZero));
    }

    @PreAuthorize("@ss.hasPermi('fms:balance:recalc')")
    @Log(title = "科目余额重算", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "科目余额重算正在执行，请勿重复提交")
    @PostMapping("/recalc/{periodId}")
    public AjaxResult recalc(@PathVariable Long periodId)
    {
        balanceService.recalc(periodId);
        return success();
    }
}
