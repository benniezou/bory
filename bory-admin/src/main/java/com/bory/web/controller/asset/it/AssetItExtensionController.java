package com.bory.web.controller.asset.it;

import jakarta.validation.Valid;

import java.util.List;

import com.bory.fms.asset.domain.AssetItComputer;
import com.bory.fms.asset.domain.AssetItInfoDevice;
import com.bory.fms.asset.domain.AssetItPortable;
import com.bory.fms.asset.domain.AssetServerInfo;
import com.bory.fms.asset.domain.AssetTransferLog;
import com.bory.fms.asset.service.IAssetItExtensionService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * IT 资产扩展档案与流转控制器（基于主资产 asset_id 挂载）
 * <p>
 * 权限口径：扩展档案与流转登记属于资产维护动作，兼容两类入口——
 * 资产台账详情抽屉（asset:info:*）与 IT 资产管理独立菜单（asset:it:*）。
 * </p>
 *
 * @author bory
 * @date 2026-12-06
 */
@RestController
@RequestMapping("/asset/it")
public class AssetItExtensionController extends BaseController
{
    @Autowired
    private IAssetItExtensionService extensionService;

    /** 信息设备扩展 */
    @PreAuthorize("@ss.hasAnyPermi('asset:info:query,asset:it:list')")
    @GetMapping("/info/{assetId}")
    public AjaxResult getInfoDevice(@PathVariable Long assetId)
    {
        return success(extensionService.getInfoDeviceByAssetId(assetId));
    }

    @PreAuthorize("@ss.hasAnyPermi('asset:info:edit,asset:it:edit')")
    @Log(title = "IT资产扩展-信息设备", businessType = BusinessType.UPDATE)
    @PostMapping("/info/save")
    public AjaxResult saveInfoDevice(@Valid @RequestBody AssetItInfoDevice body)
    {
        return toAjax(extensionService.saveOrUpdateInfoDevice(body));
    }

    /** 电脑扩展 */
    @PreAuthorize("@ss.hasAnyPermi('asset:info:query,asset:it:list')")
    @GetMapping("/computer/{assetId}")
    public AjaxResult getComputer(@PathVariable Long assetId)
    {
        return success(extensionService.getComputerByAssetId(assetId));
    }

    @PreAuthorize("@ss.hasAnyPermi('asset:info:edit,asset:it:edit')")
    @Log(title = "IT资产扩展-电脑", businessType = BusinessType.UPDATE)
    @PostMapping("/computer/save")
    public AjaxResult saveComputer(@Valid @RequestBody AssetItComputer body)
    {
        return toAjax(extensionService.saveOrUpdateComputer(body));
    }

    /** 服务器扩展 */
    @PreAuthorize("@ss.hasAnyPermi('asset:info:query,asset:it:list')")
    @GetMapping("/server/{assetId}")
    public AjaxResult getServer(@PathVariable Long assetId)
    {
        return success(extensionService.getServerByAssetId(assetId));
    }

    /** 服务器详情（主档 + 磁盘/网络/服务 + 配置历史） */
    @PreAuthorize("@ss.hasAnyPermi('asset:info:query,asset:it:list')")
    @GetMapping("/server/{assetId}/detail")
    public AjaxResult getServerDetail(@PathVariable Long assetId)
    {
        return success(extensionService.getServerDetailByAssetId(assetId));
    }

    @PreAuthorize("@ss.hasAnyPermi('asset:info:edit,asset:it:edit')")
    @Log(title = "IT资产扩展-服务器", businessType = BusinessType.UPDATE)
    @PostMapping("/server/save")
    public AjaxResult saveServer(@RequestBody AssetServerInfo body)
    {
        return toAjax(extensionService.saveOrUpdateServer(body));
    }

    /** 便携设备扩展 */
    @PreAuthorize("@ss.hasAnyPermi('asset:info:query,asset:it:list')")
    @GetMapping("/portable/{assetId}")
    public AjaxResult getPortable(@PathVariable Long assetId)
    {
        return success(extensionService.getPortableByAssetId(assetId));
    }

    @PreAuthorize("@ss.hasAnyPermi('asset:info:edit,asset:it:edit')")
    @Log(title = "IT资产扩展-便携设备", businessType = BusinessType.UPDATE)
    @PostMapping("/portable/save")
    public AjaxResult savePortable(@Valid @RequestBody AssetItPortable body)
    {
        return toAjax(extensionService.saveOrUpdatePortable(body));
    }

    /** 流转登记（动作驱动主档状态/归属迁移） */
    @PreAuthorize("@ss.hasAnyPermi('asset:info:edit,asset:it:edit')")
    @Log(title = "IT资产流转", businessType = BusinessType.UPDATE)
    @PostMapping("/transfer/execute")
    public AjaxResult executeTransfer(@Valid @RequestBody AssetTransferLog body)
    {
        return success(extensionService.executeTransfer(body));
    }

    /** 流转轨迹 */
    @PreAuthorize("@ss.hasAnyPermi('asset:info:query,asset:it:list')")
    @GetMapping("/transfer/logs/{assetId}")
    public AjaxResult listTransferLogs(@PathVariable Long assetId)
    {
        List<AssetTransferLog> list = extensionService.listTransferLogsByAssetId(assetId);
        return success(list);
    }
}
