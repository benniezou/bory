package com.bory.web.controller.asset.it;

import jakarta.validation.Valid;

import com.bory.fms.asset.domain.dto.AssetComputerSaveDTO;
import com.bory.fms.asset.domain.AssetComputerInfo;
import com.bory.fms.asset.service.IAssetComputerInfoService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 电脑台账Controller
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/asset/computer")
public class AssetComputerInfoController extends BaseController {

    private final IAssetComputerInfoService computerInfoService;

    public AssetComputerInfoController(IAssetComputerInfoService computerInfoService) {
        this.computerInfoService = computerInfoService;
    }

    @PreAuthorize("@ss.hasPermi('asset:computer:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetComputerInfo query) {
        return getDataTable(computerInfoService.pageComputers(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:computer:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(computerInfoService.getComputerById(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:computer:add')")
    @Log(title = "电脑台账", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AssetComputerSaveDTO dto) {
        Long id = computerInfoService.createComputer(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:computer:edit')")
    @Log(title = "电脑台账", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AssetComputerSaveDTO dto) {
        return toAjax(computerInfoService.updateComputer(dto));
    }

    @PreAuthorize("@ss.hasPermi('asset:computer:remove')")
    @Log(title = "电脑台账", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(computerInfoService.deleteComputers(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:computer:query')")
    @GetMapping("/{id}/config-history")
    public AjaxResult configHistory(@PathVariable Long id) {
        return success(computerInfoService.listConfigHistory(id));
    }
}
