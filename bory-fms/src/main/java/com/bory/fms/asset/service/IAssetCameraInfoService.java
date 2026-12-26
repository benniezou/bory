package com.bory.fms.asset.service;

import com.bory.fms.asset.domain.AssetCameraInfo;
import com.bory.fms.asset.domain.AssetCameraSnapshot;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 摄像头 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetCameraInfoService {
    List<AssetCameraInfo> listCameras(AssetCameraInfo query);
    IPage<AssetCameraInfo> pageCameras(Page<AssetCameraInfo> page, AssetCameraInfo query);
    AssetCameraInfo getCameraById(Long id);
    Long createCamera(AssetCameraInfo camera);
    boolean updateCamera(AssetCameraInfo camera);
    boolean deleteCameras(List<Long> ids);
    Long recordSnapshot(AssetCameraSnapshot snapshot);
    List<AssetCameraSnapshot> listSnapshots(AssetCameraSnapshot query);
    IPage<AssetCameraSnapshot> pageSnapshots(Page<AssetCameraSnapshot> page, AssetCameraSnapshot query);
}
