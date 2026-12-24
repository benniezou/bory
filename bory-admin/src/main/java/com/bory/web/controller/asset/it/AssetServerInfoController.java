package com.bory.web.controller.asset.it;

import jakarta.validation.Valid;

import com.bory.gad.asset.domain.dto.AssetServerSaveDTO;
import com.bory.gad.asset.domain.AssetServerInfo;
import com.bory.gad.asset.service.IAssetServerInfoService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 服务器台账Controller
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/asset/server")
public class AssetServerInfoController extends BaseController {

    private final IAssetServerInfoService serverInfoService;

    public AssetServerInfoController(IAssetServerInfoService serverInfoService) {
        this.serverInfoService = serverInfoService;
    }

    @PreAuthorize("@ss.hasPermi('asset:server:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetServerInfo query) {
        return getDataTable(serverInfoService.pageServers(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:server:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(serverInfoService.getServerById(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:server:query')")
    @GetMapping("/{id}/bundle")
    public AjaxResult getBundle(@PathVariable Long id) {
        return success(serverInfoService.getServerBundle(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:server:add')")
    @Log(title = "服务器台账", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AssetServerSaveDTO dto) {
        Long id = serverInfoService.createServer(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:server:edit')")
    @Log(title = "服务器台账", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AssetServerSaveDTO dto) {
        return toAjax(serverInfoService.updateServer(dto));
    }

    @PreAuthorize("@ss.hasPermi('asset:server:remove')")
    @Log(title = "服务器台账", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(serverInfoService.deleteServers(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:server:query')")
    @GetMapping("/{id}/config-history")
    public AjaxResult configHistory(@PathVariable Long id) {
        return success(serverInfoService.listConfigHistory(id));
    }
}
