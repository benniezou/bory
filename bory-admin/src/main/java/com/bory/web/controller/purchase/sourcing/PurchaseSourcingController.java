package com.bory.web.controller.purchase.sourcing;

import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.purchase.domain.SupplierMaterial;
import com.bory.purchase.domain.SupplierPrice;
import com.bory.purchase.domain.SupplierSourceRule;
import com.bory.purchase.domain.vo.SourcingRecommendation;
import com.bory.purchase.domain.vo.SourcingRequest;
import com.bory.purchase.domain.vo.SupplierSourceRuleSaveRequest;
import com.bory.purchase.service.IPurchaseSourcingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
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
 * 供货能力 / 阶梯价格 / 分配策略 / 智能选商 Controller
 * <p>
 * 供货能力是「供应商能不能供这个物料」，阶梯价挂在供货能力下，分配策略决定多家如何分单；
 * /sourcing/evaluate 只做试算不落单，采购员确认后仍走采购订单流程。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/purchase")
public class PurchaseSourcingController extends BaseController
{
    @Autowired
    private IPurchaseSourcingService purchaseSourcingService;

    /**
     * 查询供货能力列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('purchase:supply:list')")
    @GetMapping("/supply/list")
    public TableDataInfo supplyList(SupplierMaterial query)
    {
        return getDataTable(purchaseSourcingService.selectSupplyPage(startPage(), query));
    }

    /**
     * 新增/修改供货能力
     */
    @PreAuthorize("@ss.hasPermi('purchase:supply:edit')")
    @Log(title = "供应商供货能力", businessType = BusinessType.UPDATE)
    @PostMapping("/supply")
    public AjaxResult saveSupply(@Valid @RequestBody SupplierMaterial supply)
    {
        return success(purchaseSourcingService.saveSupply(supply));
    }

    /**
     * 删除供货能力（级联逻辑删价格与策略）
     */
    @PreAuthorize("@ss.hasPermi('purchase:supply:edit')")
    @Log(title = "供应商供货能力", businessType = BusinessType.DELETE)
    @DeleteMapping("/supply/{ids}")
    public AjaxResult removeSupply(@PathVariable Long[] ids)
    {
        purchaseSourcingService.deleteSupplies(ids);
        return success();
    }

    /**
     * 查询阶梯价格列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('purchase:price:list')")
    @GetMapping("/price/list")
    public TableDataInfo priceList(SupplierPrice query)
    {
        return getDataTable(purchaseSourcingService.selectPricePage(startPage(), query));
    }

    /**
     * 新增/修改阶梯价格（供货资格校验 + 防重叠）
     */
    @PreAuthorize("@ss.hasPermi('purchase:price:edit')")
    @Log(title = "供应商采购价格", businessType = BusinessType.UPDATE)
    @PostMapping("/price")
    public AjaxResult savePrice(@Valid @RequestBody SupplierPrice price)
    {
        return success(purchaseSourcingService.savePrice(price));
    }

    /**
     * 删除阶梯价格
     */
    @PreAuthorize("@ss.hasPermi('purchase:price:edit')")
    @Log(title = "供应商采购价格", businessType = BusinessType.DELETE)
    @DeleteMapping("/price/{ids}")
    public AjaxResult removePrice(@PathVariable Long[] ids)
    {
        purchaseSourcingService.deletePrices(ids);
        return success();
    }

    /**
     * 查询某物料的供应商分配策略
     */
    @PreAuthorize("@ss.hasPermi('purchase:rule:list')")
    @GetMapping("/rule/list")
    public AjaxResult ruleList(@RequestParam Long materialId)
    {
        List<SupplierSourceRule> rules = purchaseSourcingService.selectRules(materialId);
        return success(rules);
    }

    /**
     * 保存某物料某策略组的分配策略（FIXED_RATE 合计必须 100%）
     */
    @PreAuthorize("@ss.hasPermi('purchase:rule:edit')")
    @Log(title = "供应商分配策略", businessType = BusinessType.UPDATE)
    @PostMapping("/rule")
    public AjaxResult saveRules(@Valid @RequestBody SupplierSourceRuleSaveRequest request)
    {
        purchaseSourcingService.saveRules(request.getMaterialId(), request.getAllocationGroup(), request.getRules());
        return success();
    }

    /**
     * 智能选商试算：返回各供应商可比报价、建议采购量与风险
     */
    @PreAuthorize("@ss.hasPermi('purchase:sourcing:evaluate')")
    @PostMapping("/sourcing/evaluate")
    public AjaxResult evaluate(@Valid @RequestBody SourcingRequest request)
    {
        List<SourcingRecommendation> rows = purchaseSourcingService.evaluate(request);
        return success(rows);
    }
}
