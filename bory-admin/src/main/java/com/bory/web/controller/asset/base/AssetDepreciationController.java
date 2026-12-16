package com.bory.web.controller.asset.base;

import com.bory.gad.asset.domain.AssetDepreciation;
import com.bory.gad.asset.domain.dto.AssetDepreciationPreviewDTO;
import com.bory.gad.asset.domain.dto.AssetDepreciationReverseDTO;
import com.bory.gad.asset.domain.dto.AssetDepreciationRunDTO;
import com.bory.gad.asset.service.IAssetDepreciationService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 折旧计提Controller
 * <p>
 * 期间（company_id, period_month）唯一，同期重复计提由服务层拒绝；
 * 批次详情返回批次与逐资产明细。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/asset/depreciation")
public class AssetDepreciationController extends BaseController
{
    @Autowired
    private IAssetDepreciationService depreciationService;

    /**
     * 折旧批次分页（批次号/期间/状态/日期）
     */
    @PreAuthorize("@ss.hasPermi('asset:depreciation:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetDepreciation query)
    {
        return getDataTable(depreciationService.selectBatchPage(startPage(), query));
    }

    /**
     * 折旧批次详情（批次 + 逐资产明细）
     */
    @PreAuthorize("@ss.hasPermi('asset:depreciation:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(depreciationService.selectBatchDetail(id));
    }

    /**
     * 执行月度计提
     * <p>批次号为 String，必须走 AjaxResult.success(msg, data)，避免命中 success(String msg) 只下发 msg。</p>
     */
    @PreAuthorize("@ss.hasPermi('asset:depreciation:run')")
    @Log(title = "折旧计提", businessType = BusinessType.INSERT)
    @PostMapping("/run")
    public AjaxResult run(@Validated @RequestBody AssetDepreciationRunDTO dto)
    {
        return AjaxResult.success("计提成功", depreciationService.runDepreciation(dto.getPeriodMonth()));
    }

    /**
     * 折旧试算（纯读）：逐行金额与正式计提同口径，不写任何表
     */
    @PreAuthorize("@ss.hasPermi('asset:depreciation:preview')")
    @PostMapping("/preview")
    public AjaxResult preview(@Validated @RequestBody AssetDepreciationPreviewDTO dto)
    {
        return success(depreciationService.preview(dto));
    }

    /**
     * 人工冲销已过账批次
     * <p>冲销批次ID 是 Long 包装类型，必须走 AjaxResult.success(msg, data)，
     * 否则会命中 success(String msg) 只下发消息。</p>
     */
    @PreAuthorize("@ss.hasPermi('asset:depreciation:reverse')")
    @Log(title = "折旧冲销", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id, @Validated @RequestBody AssetDepreciationReverseDTO dto)
    {
        return AjaxResult.success("冲销成功", depreciationService.reverse(id, dto.getReason()));
    }
}
