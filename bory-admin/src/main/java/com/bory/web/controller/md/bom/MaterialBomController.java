package com.bory.web.controller.md.bom;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.material.domain.MaterialBom;
import com.bory.material.service.IMaterialBomService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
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
 * BOM 主表Controller（版本台账与草稿维护）
 * <p>
 * 提供 BOM 主表的 RESTful API 接口，包括：
 * - 分页列表查询（GET /material/bom/list）
 * - 详情查询（GET /material/bom/{id}，含子件明细与替代料）
 * - 新增草稿（POST /material/bom，单号由编码中心发号）
 * - 修改草稿（PUT /material/bom，仅草稿可改）
 * - 删除草稿（DELETE /material/bom/{ids}，子件与替代料物理清理）
 * 子件明细保存、复制升版、发布生效、ECN 查询见 {@link MaterialBomLifecycleController}，
 * 多级展开与毛需求见 {@link MaterialBomEngineController}。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/material/bom")
public class MaterialBomController extends BaseController
{
    @Autowired
    private IMaterialBomService bomService;

    /**
     * 查询BOM版本台账（分页）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:list')")
    @GetMapping("/list")
    public TableDataInfo list(MaterialBom bom)
    {
        return getDataTable(bomService.selectBomPage(startPage(), bom));
    }

    /**
     * 获取BOM详情（含子件明细与替代料）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(bomService.selectBomById(id));
    }

    /**
     * 新增BOM草稿（单号由编码中心按 BOM 规则发号）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:add')")
    @Log(title = "BOM管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody MaterialBom bom)
    {
        return toAjax(bomService.insertBom(bom));
    }

    /**
     * 修改BOM草稿（编码、成品料号、状态不可变更）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:edit')")
    @Log(title = "BOM管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody MaterialBom bom)
    {
        return toAjax(bomService.updateBom(bom));
    }

    /**
     * 删除BOM草稿（仅草稿允许删除，子件与替代料物理清理）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:remove')")
    @Log(title = "BOM管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(bomService.deleteBomByIds(ids));
    }
}
