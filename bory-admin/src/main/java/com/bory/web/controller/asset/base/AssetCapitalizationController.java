package com.bory.web.controller.asset.base;

import com.bory.gad.asset.domain.dto.AssetCapitalizationConfirmDTO;
import com.bory.gad.asset.domain.dto.AssetCapitalizationDiscardDTO;
import com.bory.gad.asset.domain.dto.AssetCapitalizationQuery;
import com.bory.gad.asset.service.IAssetCapitalizationService;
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
 * 待转固池Controller
 * <p>
 * 转固确认按数量逐台建卡并同事务回写池行；放弃转固仅限未转固行。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@RestController
@RequestMapping("/asset/capitalization")
public class AssetCapitalizationController extends BaseController
{
    @Autowired
    private IAssetCapitalizationService capitalizationService;

    /**
     * 待转固池分页（状态/收货单号/物料/供应商/关键字/验收日期）
     */
    @PreAuthorize("@ss.hasPermi('asset:capitalization:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetCapitalizationQuery query)
    {
        return getDataTable(capitalizationService.selectPage(startPage(), query));
    }

    /**
     * 待转固池详情（含剩余可转固量）
     */
    @PreAuthorize("@ss.hasPermi('asset:capitalization:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(capitalizationService.selectDetail(id));
    }

    /**
     * 转固确认
     */
    @PreAuthorize("@ss.hasPermi('asset:capitalization:confirm')")
    @Log(title = "转固确认", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id, @Validated @RequestBody AssetCapitalizationConfirmDTO dto)
    {
        return AjaxResult.success("转固成功", capitalizationService.confirm(id, dto));
    }

    /**
     * 放弃转固
     */
    @PreAuthorize("@ss.hasPermi('asset:capitalization:discard')")
    @Log(title = "放弃转固", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/discard")
    public AjaxResult discard(@PathVariable Long id,
            @Validated @RequestBody(required = false) AssetCapitalizationDiscardDTO dto)
    {
        capitalizationService.discard(id, dto == null ? null : dto.getDiscardReason());
        return success();
    }
}
