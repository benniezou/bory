package com.bory.gad.asset.service.impl;

import com.bory.gad.asset.domain.AssetSurveillanceDevice;
import com.bory.gad.asset.domain.vo.ItEquipmentLinkVO;
import com.bory.gad.asset.mapper.AssetEquipmentLinkMapper;
import com.bory.gad.asset.mapper.AssetSurveillanceDeviceMapper;
import com.bory.gad.asset.service.IAssetSurveillanceDeviceService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class AssetSurveillanceDeviceServiceImpl implements IAssetSurveillanceDeviceService {

    private final AssetSurveillanceDeviceMapper deviceMapper;

    private final AssetEquipmentLinkMapper equipmentLinkMapper;

    public AssetSurveillanceDeviceServiceImpl(AssetSurveillanceDeviceMapper deviceMapper,
                                              AssetEquipmentLinkMapper equipmentLinkMapper) {
        this.deviceMapper = deviceMapper;
        this.equipmentLinkMapper = equipmentLinkMapper;
    }

    @Override
    public List<AssetSurveillanceDevice> listDevices(AssetSurveillanceDevice query) {
        return deviceMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetSurveillanceDevice> pageDevices(Page<AssetSurveillanceDevice> page, AssetSurveillanceDevice query) {
        return deviceMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetSurveillanceDevice> buildQueryWrapper(AssetSurveillanceDevice query) {
        LambdaQueryWrapper<AssetSurveillanceDevice> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetSurveillanceDevice::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetSurveillanceDevice::getFactoryId, query.getFactoryId());
            if (query.getAssetId() != null) wrapper.eq(AssetSurveillanceDevice::getAssetId, query.getAssetId());
            if (StringUtils.hasText(query.getDeviceCode())) wrapper.like(AssetSurveillanceDevice::getDeviceCode, query.getDeviceCode().trim());
            if (StringUtils.hasText(query.getDeviceName())) wrapper.like(AssetSurveillanceDevice::getDeviceName, query.getDeviceName().trim());
            if (StringUtils.hasText(query.getDeviceType())) wrapper.eq(AssetSurveillanceDevice::getDeviceType, query.getDeviceType().trim());
            if (StringUtils.hasText(query.getIpAddress())) wrapper.eq(AssetSurveillanceDevice::getIpAddress, query.getIpAddress().trim());
            if (StringUtils.hasText(query.getDeviceStatus())) wrapper.eq(AssetSurveillanceDevice::getDeviceStatus, query.getDeviceStatus().trim());
        }
        wrapper.orderByDesc(AssetSurveillanceDevice::getGmtCreate);
        return wrapper;
    }

    @Override
    public AssetSurveillanceDevice getDeviceById(Long id) {
        if (id == null) throw new ServiceException("监控主机ID不能为空");
        AssetSurveillanceDevice device = deviceMapper.selectById(id);
        if (device == null) throw new ServiceException("监控主机不存在: " + id);
        return device;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDevice(AssetSurveillanceDevice device) {
        if (device == null) throw new ServiceException("监控主机参数不能为空");
        validateCreate(device);
        device.setEquipmentId(equipmentIdOf(device.getAssetId()));
        checkUniqueConstraints(device, null);

        if (device.getCompanyId() == null) device.setCompanyId(0L);
        if (device.getFactoryId() == null) device.setFactoryId(0L);
        if (!StringUtils.hasText(device.getPlantCode())) device.setPlantCode("");
        device.setDeviceCode(device.getDeviceCode().trim());
        device.setDeviceName(device.getDeviceName().trim());
        device.setDeviceType(device.getDeviceType().trim());
        device.setDeviceStatus(device.getDeviceStatus().trim());
        if (device.getVersion() == null) device.setVersion(0);

        deviceMapper.insert(device);
        return device.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDevice(AssetSurveillanceDevice incoming) {
        if (incoming == null || incoming.getId() == null) throw new ServiceException("更新时监控主机ID不能为空");
        AssetSurveillanceDevice existing = getDeviceById(incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "监控主机");

        if (StringUtils.hasText(incoming.getDeviceCode())) existing.setDeviceCode(incoming.getDeviceCode().trim());
        if (StringUtils.hasText(incoming.getDeviceName())) existing.setDeviceName(incoming.getDeviceName().trim());
        if (StringUtils.hasText(incoming.getDeviceType())) existing.setDeviceType(incoming.getDeviceType().trim());
        if (StringUtils.hasText(incoming.getDeviceStatus())) existing.setDeviceStatus(incoming.getDeviceStatus().trim());
        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        existing.setAssetId(incoming.getAssetId());
        existing.setEquipmentId(equipmentIdOf(existing.getAssetId()));
        existing.setBrand(incoming.getBrand());
        existing.setModel(incoming.getModel());
        existing.setIpAddress(incoming.getIpAddress());
        existing.setPort(incoming.getPort());
        existing.setChannelCount(incoming.getChannelCount());
        existing.setStorageCapacity(incoming.getStorageCapacity());
        existing.setInstallationLocation(incoming.getInstallationLocation());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        checkUniqueConstraints(existing, existing.getId());

        OptimisticLockUtils.checkUpdated(deviceMapper.updateById(existing), "监控主机");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDevices(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除监控主机ID列表不能为空");
        return deviceMapper.deleteBatchIds(ids) > 0;
    }

    private void validateCreate(AssetSurveillanceDevice device) {
        if (!StringUtils.hasText(device.getDeviceCode())) throw new ServiceException("监控设备编号不能为空");
        if (!StringUtils.hasText(device.getDeviceName())) throw new ServiceException("监控设备名称不能为空");
        if (!StringUtils.hasText(device.getDeviceType())) throw new ServiceException("监控设备类型不能为空");
        if (!StringUtils.hasText(device.getDeviceStatus())) throw new ServiceException("监控设备状态不能为空");
    }

    private void checkUniqueConstraints(AssetSurveillanceDevice target, Long excludeId) {
        LambdaQueryWrapper<AssetSurveillanceDevice> byCode = new LambdaQueryWrapper<>();
        byCode.eq(AssetSurveillanceDevice::getDeviceCode, target.getDeviceCode().trim());
        if (excludeId != null) byCode.ne(AssetSurveillanceDevice::getId, excludeId);
        if (deviceMapper.selectCount(byCode) > 0) {
            throw new ServiceException("监控设备编号已存在: " + target.getDeviceCode());
        }

        if (target.getAssetId() != null) {
            LambdaQueryWrapper<AssetSurveillanceDevice> byAsset = new LambdaQueryWrapper<>();
            byAsset.eq(AssetSurveillanceDevice::getAssetId, target.getAssetId());
            if (excludeId != null) byAsset.ne(AssetSurveillanceDevice::getId, excludeId);
            if (deviceMapper.selectCount(byAsset) > 0) {
                throw new ServiceException("该资产已绑定其他有效监控主机: assetId=" + target.getAssetId());
            }
        }

        if (target.getEquipmentId() != null) {
            LambdaQueryWrapper<AssetSurveillanceDevice> byEquipment = new LambdaQueryWrapper<>();
            byEquipment.eq(AssetSurveillanceDevice::getEquipmentId, target.getEquipmentId());
            if (excludeId != null) byEquipment.ne(AssetSurveillanceDevice::getId, excludeId);
            if (deviceMapper.selectCount(byEquipment) > 0) {
                throw new ServiceException("该设备身份已绑定其他有效监控主机: equipmentId=" + target.getEquipmentId());
            }
        }
    }

    private Long equipmentIdOf(Long assetId) {
        if (assetId == null) return null;
        ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(assetId);
        return link == null ? null : link.getEquipmentId();
    }
}
