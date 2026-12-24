package com.bory.web.controller.md.bom;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.material.domain.dto.MaterialBomCycleCheckDTO;
import com.bory.material.domain.dto.MaterialBomExpandQueryDTO;
import com.bory.material.service.IMaterialBomEngineService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * BOM 引擎Controller（循环校验、多级展开、毛需求试算）
 * <p>
 * 只读接口为主，不落库：展开与汇总均基于「已发布 + 默认版本」的 BOM 内存计算，
 * 可直接用于工单发料预览与 MRP 试算。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/material/bom/engine")
public class MaterialBomEngineController extends BaseController
{
    @Autowired
    private IMaterialBomEngineService bomEngineService;

    /**
     * 多级 BOM 树形递归展开
     */
    @PreAuthorize("@ss.hasPermi('material:bom:query')")
    @GetMapping("/tree")
    public AjaxResult tree(@Valid MaterialBomExpandQueryDTO query)
    {
        return success(bomEngineService.expandBomTree(
                query.getMaterialId(), query.getBomType(), query.getTargetQty()));
    }

    /**
     * 物料毛需求汇总计算（虚拟件自动穿透）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:query')")
    @GetMapping("/requirements")
    public TableDataInfo requirements(@Valid MaterialBomExpandQueryDTO query)
    {
        return getPlainTable(bomEngineService.calculateGrossRequirements(
                query.getMaterialId(), query.getBomType(), query.getTargetQty()));
    }

    /**
     * 循环引用校验（保存前预检，不落库）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:query')")
    @PostMapping("/check-cycle")
    public AjaxResult checkCycle(@Valid @RequestBody MaterialBomCycleCheckDTO dto)
    {
        bomEngineService.validateNoCircularReference(dto.getBomId(), dto.getItemList());
        return success();
    }

    /**
     * 物料反查（where-used）：哪些 BOM 用到了该物料
     */
    @PreAuthorize("@ss.hasPermi('material:bom:query')")
    @GetMapping("/where-used")
    public AjaxResult whereUsed(@RequestParam Long materialId,
                                @RequestParam(required = false) String bomType)
    {
        return success(bomEngineService.findWhereUsed(materialId, bomType));
    }
}
