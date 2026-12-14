package com.bory.web.controller.fms.gl;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.dto.PeriodGenerateRequest;
import com.bory.fms.service.IFmPeriodService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 会计期间 */
@RestController
@RequestMapping("/fms/gl/period")
public class FmPeriodController extends BaseController
{
    private final IFmPeriodService periodService;

    public FmPeriodController(IFmPeriodService periodService)
    {
        this.periodService = periodService;
    }

    @PreAuthorize("@ss.hasPermi('fms:period:list')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam(required = false) Integer fiscalYear)
    {
        return success(periodService.selectList(fiscalYear));
    }

    @PreAuthorize("@ss.hasPermi('fms:period:list')")
    @GetMapping("/page")
    public TableDataInfo page(FmGlPeriod query)
    {
        return getDataTable(periodService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('fms:period:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(periodService.selectById(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:period:generate')")
    @Log(title = "会计期间", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "会计期间生成正在处理，请勿重复提交")
    @PostMapping("/generate")
    public AjaxResult generate(@Valid @RequestBody PeriodGenerateRequest request)
    {
        return success(periodService.generate(request == null ? null : request.getFiscalYear()));
    }
}
