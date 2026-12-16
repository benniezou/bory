package com.bory.web.controller.asset.it;

import jakarta.validation.Valid;

import com.bory.gad.asset.domain.AssetCameraInfo;
import com.bory.gad.asset.domain.AssetCameraSnapshot;
import com.bory.gad.asset.domain.AssetSurveillanceDevice;
import com.bory.gad.asset.service.IAssetCameraInfoService;
import com.bory.gad.asset.service.IAssetSurveillanceDeviceService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * 安防监控（主机/摄像头/抓拍）Controller
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/asset/surveillance")
public class AssetSurveillanceController extends BaseController {

    private final IAssetSurveillanceDeviceService deviceService;
    private final IAssetCameraInfoService cameraService;

    public AssetSurveillanceController(IAssetSurveillanceDeviceService deviceService,
                                         IAssetCameraInfoService cameraService) {
        this.deviceService = deviceService;
        this.cameraService = cameraService;
    }

    @PreAuthorize("@ss.hasPermi('asset:surveillance:list')")
    @GetMapping("/device/list")
    public TableDataInfo listDevices(AssetSurveillanceDevice query) {
        return getDataTable(deviceService.pageDevices(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:surveillance:query')")
    @GetMapping("/device/{id}")
    public AjaxResult deviceDetail(@PathVariable Long id) {
        return success(deviceService.getDeviceById(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:surveillance:add')")
    @Log(title = "监控主机", businessType = BusinessType.INSERT)
    @PostMapping("/device")
    public AjaxResult createDevice(@RequestBody AssetSurveillanceDevice device) {
        Long id = deviceService.createDevice(device);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:surveillance:edit')")
    @Log(title = "监控主机", businessType = BusinessType.UPDATE)
    @PutMapping("/device")
    public AjaxResult updateDevice(@RequestBody AssetSurveillanceDevice device) {
        return toAjax(deviceService.updateDevice(device));
    }

    @PreAuthorize("@ss.hasPermi('asset:surveillance:remove')")
    @Log(title = "监控主机", businessType = BusinessType.DELETE)
    @DeleteMapping("/device/{ids}")
    public AjaxResult deleteDevices(@PathVariable Long[] ids) {
        return toAjax(deviceService.deleteDevices(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:camera:list')")
    @GetMapping("/camera/list")
    public TableDataInfo listCameras(AssetCameraInfo query) {
        return getDataTable(cameraService.pageCameras(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('asset:camera:query')")
    @GetMapping("/camera/{id}")
    public AjaxResult cameraDetail(@PathVariable Long id) {
        return success(cameraService.getCameraById(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:camera:add')")
    @Log(title = "摄像头设备", businessType = BusinessType.INSERT)
    @PostMapping("/camera")
    public AjaxResult createCamera(@RequestBody AssetCameraInfo camera) {
        Long id = cameraService.createCamera(camera);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:camera:edit')")
    @Log(title = "摄像头设备", businessType = BusinessType.UPDATE)
    @PutMapping("/camera")
    public AjaxResult updateCamera(@RequestBody AssetCameraInfo camera) {
        return toAjax(cameraService.updateCamera(camera));
    }

    @PreAuthorize("@ss.hasPermi('asset:camera:remove')")
    @Log(title = "摄像头设备", businessType = BusinessType.DELETE)
    @DeleteMapping("/camera/{ids}")
    public AjaxResult deleteCameras(@PathVariable Long[] ids) {
        return toAjax(cameraService.deleteCameras(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('asset:camera:edit')")
    @Log(title = "摄像头抓拍记录", businessType = BusinessType.INSERT)
    @PostMapping("/snapshot")
    public AjaxResult recordSnapshot(@Valid @RequestBody AssetCameraSnapshot snapshot) {
        Long id = cameraService.recordSnapshot(snapshot);
        return AjaxResult.success("截图记录成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('asset:camera:query')")
    @GetMapping("/snapshot/list")
    public TableDataInfo listSnapshots(AssetCameraSnapshot query) {
        return getDataTable(cameraService.pageSnapshots(startPage(), query));
    }
}
