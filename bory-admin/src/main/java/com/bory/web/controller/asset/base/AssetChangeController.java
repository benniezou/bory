package com.bory.web.controller.asset.base;

import com.bory.gad.asset.domain.AssetChangeRecord;
import com.bory.gad.asset.domain.dto.AssetChangeDTO;
import com.bory.gad.asset.service.IAssetChangeService;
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
 * 资产变更调拨Controller
 * <p>
 * 变更台账只增不改不删：本层不提供 PUT/DELETE；before 快照由服务端锁定资产后回读。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/asset/change")
public class AssetChangeController extends BaseController
{
    @Autowired
    private IAssetChangeService changeService;

    /**
     * 变更台账分页（单号/资产/类型/日期）
     */
    @PreAuthorize("@ss.hasPermi('asset:change:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetChangeRecord query)
    {
        return getDataTable(changeService.selectChangePage(startPage(), query));
    }

    /**
     * 变更记录详情
     */
    @PreAuthorize("@ss.hasPermi('asset:change:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(changeService.selectChangeDetail(id));
    }

    /**
     * 登记变更（领用/调拨/退库/状态变更）
     */
    @PreAuthorize("@ss.hasPermi('asset:change:add')")
    @Log(title = "资产变更", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody AssetChangeDTO dto)
    {
        return success(changeService.createChange(dto));
    }
}
