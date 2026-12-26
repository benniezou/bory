package com.bory.web.controller.asset.base;

import com.bory.fms.asset.domain.AssetScrapRecord;
import com.bory.fms.asset.domain.dto.AssetScrapDTO;
import com.bory.fms.asset.service.IAssetScrapService;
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
 * 资产报废Controller
 * <p>
 * 报废为单资产单次终态：资产置 SCRAPPED 后变更/点检/报修/折旧均被各自服务拒绝；
 * 存在未完结维修单时需先完结或置为无法修复。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/asset/scrap")
public class AssetScrapController extends BaseController
{
    @Autowired
    private IAssetScrapService scrapService;

    /**
     * 报废单分页（单号/资产编号/审批状态/日期）
     */
    @PreAuthorize("@ss.hasPermi('asset:scrap:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetScrapRecord query)
    {
        return getDataTable(scrapService.selectScrapPage(startPage(), query));
    }

    /**
     * 报废单详情
     */
    @PreAuthorize("@ss.hasPermi('asset:scrap:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(scrapService.selectScrapDetail(id));
    }

    /**
     * 办理报废
     */
    @PreAuthorize("@ss.hasPermi('asset:scrap:add')")
    @Log(title = "资产报废", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody AssetScrapDTO dto)
    {
        return success(scrapService.createScrap(dto));
    }
}
