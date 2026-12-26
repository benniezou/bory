package com.bory.fms.asset.service;

import com.bory.fms.asset.domain.AssetSurveillanceDevice;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 监控主机 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetSurveillanceDeviceService {
    List<AssetSurveillanceDevice> listDevices(AssetSurveillanceDevice query);
    IPage<AssetSurveillanceDevice> pageDevices(Page<AssetSurveillanceDevice> page, AssetSurveillanceDevice query);
    AssetSurveillanceDevice getDeviceById(Long id);
    Long createDevice(AssetSurveillanceDevice device);
    boolean updateDevice(AssetSurveillanceDevice device);
    boolean deleteDevices(List<Long> ids);
}
