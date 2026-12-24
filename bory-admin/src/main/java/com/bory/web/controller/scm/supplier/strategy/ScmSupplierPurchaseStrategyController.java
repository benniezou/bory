package com.bory.web.controller.scm.supplier.strategy;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos;
import com.bory.scm.supplier.strategy.service.IScmSupplierPurchaseStrategyService;

import jakarta.validation.Valid;

/**
 * SCM G11 供应商采购策略接口。
 */
@RestController
@RequestMapping("/scm/supplier/strategy")
public class ScmSupplierPurchaseStrategyController extends BaseController
{
    private final IScmSupplierPurchaseStrategyService strategyService;

    public ScmSupplierPurchaseStrategyController(IScmSupplierPurchaseStrategyService strategyService)
    {
        this.strategyService = strategyService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:list')")
    @GetMapping("/list")
    public TableDataInfo listStrategies(ScmSupplierStrategyDtos.StrategyQuery query)
    {
        return getDataTable(strategyService.pageStrategies(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:query')")
    @GetMapping("/{strategyId}")
    public AjaxResult getStrategy(@PathVariable Long strategyId)
    {
        return success(strategyService.strategyDetail(strategyId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:add')")
    @RepeatSubmit(interval = 5000, message = "采购策略正在保存，请勿重复提交")
    @Log(title = "SCM供应商采购策略", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult addStrategy(
            @Valid @RequestBody ScmSupplierStrategyDtos.StrategyCreateRequest request)
    {
        return success(strategyService.createStrategy(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:version:list')")
    @GetMapping("/{strategyId}/versions")
    public AjaxResult listVersions(@PathVariable Long strategyId)
    {
        return success(strategyService.strategyVersions(strategyId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:version:query')")
    @GetMapping("/version/{versionId}")
    public AjaxResult getVersion(@PathVariable Long versionId)
    {
        return success(strategyService.strategyVersionDetail(versionId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:version:add')")
    @RepeatSubmit(interval = 5000, message = "采购策略版本正在保存，请勿重复提交")
    @Log(title = "SCM供应商采购策略版本", businessType = BusinessType.INSERT)
    @PostMapping("/{strategyId}/version")
    public AjaxResult addVersion(@PathVariable Long strategyId,
            @Valid @RequestBody ScmSupplierStrategyDtos.StrategyVersionCreateRequest request)
    {
        return success(strategyService.createStrategyVersion(strategyId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:version:publish')")
    @RepeatSubmit(interval = 5000, message = "采购策略版本正在发布，请勿重复提交")
    @Log(title = "SCM供应商采购策略版本", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/publish")
    public AjaxResult publishVersion(@PathVariable Long versionId)
    {
        return success(strategyService.publishStrategyVersion(versionId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:strategy:resolve')")
    @PostMapping("/resolve")
    public AjaxResult resolveStrategy(
            @Valid @RequestBody ScmSupplierStrategyDtos.StrategyResolveRequest request)
    {
        return success(strategyService.resolveStrategy(request));
    }
}
