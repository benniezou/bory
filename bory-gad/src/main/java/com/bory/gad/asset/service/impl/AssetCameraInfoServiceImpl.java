package com.bory.gad.asset.service.impl;

import com.bory.gad.asset.domain.AssetCameraInfo;
import com.bory.gad.asset.domain.AssetCameraSnapshot;
import com.bory.gad.asset.domain.vo.ItEquipmentLinkVO;
import com.bory.gad.asset.mapper.AssetCameraInfoMapper;
import com.bory.gad.asset.mapper.AssetCameraSnapshotMapper;
import com.bory.gad.asset.mapper.AssetEquipmentLinkMapper;
import com.bory.gad.asset.service.IAssetCameraInfoService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AssetCameraInfoServiceImpl implements IAssetCameraInfoService {

    private final AssetCameraInfoMapper cameraMapper;
    private final AssetCameraSnapshotMapper snapshotMapper;
    private final AssetEquipmentLinkMapper equipmentLinkMapper;

    public AssetCameraInfoServiceImpl(AssetCameraInfoMapper cameraMapper,
                                      AssetCameraSnapshotMapper snapshotMapper,
                                      AssetEquipmentLinkMapper equipmentLinkMapper) {
        this.cameraMapper = cameraMapper;
        this.snapshotMapper = snapshotMapper;
        this.equipmentLinkMapper = equipmentLinkMapper;
    }

    @Override
    public List<AssetCameraInfo> listCameras(AssetCameraInfo query) {
        return cameraMapper.selectList(buildCameraWrapper(query));
    }

    @Override
    public IPage<AssetCameraInfo> pageCameras(Page<AssetCameraInfo> page, AssetCameraInfo query) {
        return cameraMapper.selectPage(page, buildCameraWrapper(query));
    }

    private LambdaQueryWrapper<AssetCameraInfo> buildCameraWrapper(AssetCameraInfo query) {
        LambdaQueryWrapper<AssetCameraInfo> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetCameraInfo::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetCameraInfo::getFactoryId, query.getFactoryId());
            if (query.getAssetId() != null) wrapper.eq(AssetCameraInfo::getAssetId, query.getAssetId());
            if (query.getSurveillanceDeviceId() != null) wrapper.eq(AssetCameraInfo::getSurveillanceDeviceId, query.getSurveillanceDeviceId());
            if (StringUtils.hasText(query.getCameraCode())) wrapper.like(AssetCameraInfo::getCameraCode, query.getCameraCode().trim());
            if (StringUtils.hasText(query.getCameraName())) wrapper.like(AssetCameraInfo::getCameraName, query.getCameraName().trim());
            if (StringUtils.hasText(query.getCameraType())) wrapper.eq(AssetCameraInfo::getCameraType, query.getCameraType().trim());
            if (StringUtils.hasText(query.getIpAddress())) wrapper.eq(AssetCameraInfo::getIpAddress, query.getIpAddress().trim());
            if (StringUtils.hasText(query.getCameraStatus())) wrapper.eq(AssetCameraInfo::getCameraStatus, query.getCameraStatus().trim());
        }
        wrapper.orderByDesc(AssetCameraInfo::getGmtCreate);
        return wrapper;
    }

    @Override
    public AssetCameraInfo getCameraById(Long id) {
        if (id == null) throw new ServiceException("摄像头ID不能为空");
        AssetCameraInfo camera = cameraMapper.selectById(id);
        if (camera == null) throw new ServiceException("摄像头不存在: " + id);
        return camera;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCamera(AssetCameraInfo camera) {
        if (camera == null) throw new ServiceException("摄像头参数不能为空");
        validateCreate(camera);
        camera.setEquipmentId(equipmentIdOf(camera.getAssetId()));
        checkUniqueConstraints(camera, null);

        if (camera.getCompanyId() == null) camera.setCompanyId(0L);
        if (camera.getFactoryId() == null) camera.setFactoryId(0L);
        if (!StringUtils.hasText(camera.getPlantCode())) camera.setPlantCode("");
        camera.setCameraCode(camera.getCameraCode().trim());
        camera.setCameraName(camera.getCameraName().trim());
        camera.setCameraStatus(camera.getCameraStatus().trim());
        if (camera.getRecordingEnabled() == null) camera.setRecordingEnabled(1);
        if (camera.getVersion() == null) camera.setVersion(0);

        cameraMapper.insert(camera);
        return camera.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCamera(AssetCameraInfo incoming) {
        if (incoming == null || incoming.getId() == null) throw new ServiceException("更新时摄像头ID不能为空");
        AssetCameraInfo existing = getCameraById(incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "摄像头");

        if (StringUtils.hasText(incoming.getCameraCode())) existing.setCameraCode(incoming.getCameraCode().trim());
        if (StringUtils.hasText(incoming.getCameraName())) existing.setCameraName(incoming.getCameraName().trim());
        if (StringUtils.hasText(incoming.getCameraStatus())) existing.setCameraStatus(incoming.getCameraStatus().trim());
        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        existing.setAssetId(incoming.getAssetId());
        existing.setEquipmentId(equipmentIdOf(existing.getAssetId()));
        existing.setSurveillanceDeviceId(incoming.getSurveillanceDeviceId());
        existing.setCameraType(incoming.getCameraType());
        existing.setBrand(incoming.getBrand());
        existing.setModel(incoming.getModel());
        existing.setChannelNo(incoming.getChannelNo());
        existing.setIpAddress(incoming.getIpAddress());
        existing.setInstallationLocation(incoming.getInstallationLocation());
        existing.setStreamProtocol(incoming.getStreamProtocol());
        existing.setStreamResourceKey(incoming.getStreamResourceKey());
        existing.setSnapshotAddress(incoming.getSnapshotAddress());
        if (incoming.getRecordingEnabled() != null) existing.setRecordingEnabled(incoming.getRecordingEnabled());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        checkUniqueConstraints(existing, existing.getId());

        OptimisticLockUtils.checkUpdated(cameraMapper.updateById(existing), "摄像头");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCameras(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除摄像头ID列表不能为空");
        return cameraMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long recordSnapshot(AssetCameraSnapshot snapshot) {
        if (snapshot == null) throw new ServiceException("截图流水参数不能为空");
        if (snapshot.getCameraId() == null) throw new ServiceException("摄像头ID不能为空");
        if (!StringUtils.hasText(snapshot.getSnapshotUrl())) throw new ServiceException("截图文件地址不能为空");

        AssetCameraInfo camera = getCameraById(snapshot.getCameraId());

        if (snapshot.getCompanyId() == null) snapshot.setCompanyId(camera.getCompanyId());
        if (snapshot.getFactoryId() == null) snapshot.setFactoryId(camera.getFactoryId());
        if (!StringUtils.hasText(snapshot.getPlantCode())) snapshot.setPlantCode(camera.getPlantCode());
        if (snapshot.getSnapshotTime() == null) snapshot.setSnapshotTime(LocalDateTime.now());
        if (snapshot.getVersion() == null) snapshot.setVersion(0);

        snapshotMapper.insert(snapshot);

        camera.setSnapshotAddress(snapshot.getSnapshotUrl().trim());
        cameraMapper.updateById(camera);
        return snapshot.getId();
    }

    @Override
    public List<AssetCameraSnapshot> listSnapshots(AssetCameraSnapshot query) {
        return snapshotMapper.selectList(buildSnapshotWrapper(query));
    }

    @Override
    public IPage<AssetCameraSnapshot> pageSnapshots(Page<AssetCameraSnapshot> page, AssetCameraSnapshot query) {
        return snapshotMapper.selectPage(page, buildSnapshotWrapper(query));
    }

    private LambdaQueryWrapper<AssetCameraSnapshot> buildSnapshotWrapper(AssetCameraSnapshot query) {
        LambdaQueryWrapper<AssetCameraSnapshot> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetCameraSnapshot::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetCameraSnapshot::getFactoryId, query.getFactoryId());
            if (query.getCameraId() != null) wrapper.eq(AssetCameraSnapshot::getCameraId, query.getCameraId());
            if (query.getInspectionRecordId() != null) wrapper.eq(AssetCameraSnapshot::getInspectionRecordId, query.getInspectionRecordId());
            if (StringUtils.hasText(query.getSnapshotSource())) wrapper.eq(AssetCameraSnapshot::getSnapshotSource, query.getSnapshotSource().trim());
        }
        wrapper.orderByDesc(AssetCameraSnapshot::getSnapshotTime).orderByDesc(AssetCameraSnapshot::getId);
        return wrapper;
    }

    private void validateCreate(AssetCameraInfo camera) {
        if (!StringUtils.hasText(camera.getCameraCode())) throw new ServiceException("摄像头编号不能为空");
        if (!StringUtils.hasText(camera.getCameraName())) throw new ServiceException("摄像头名称不能为空");
        if (!StringUtils.hasText(camera.getCameraStatus())) throw new ServiceException("摄像头状态不能为空");
    }

    private void checkUniqueConstraints(AssetCameraInfo target, Long excludeId) {
        LambdaQueryWrapper<AssetCameraInfo> byCode = new LambdaQueryWrapper<>();
        byCode.eq(AssetCameraInfo::getCameraCode, target.getCameraCode().trim());
        if (excludeId != null) byCode.ne(AssetCameraInfo::getId, excludeId);
        if (cameraMapper.selectCount(byCode) > 0) {
            throw new ServiceException("摄像头编号已存在: " + target.getCameraCode());
        }

        if (target.getAssetId() != null) {
            LambdaQueryWrapper<AssetCameraInfo> byAsset = new LambdaQueryWrapper<>();
            byAsset.eq(AssetCameraInfo::getAssetId, target.getAssetId());
            if (excludeId != null) byAsset.ne(AssetCameraInfo::getId, excludeId);
            if (cameraMapper.selectCount(byAsset) > 0) {
                throw new ServiceException("该资产已绑定其他有效摄像头: assetId=" + target.getAssetId());
            }
        }

        if (target.getEquipmentId() != null) {
            LambdaQueryWrapper<AssetCameraInfo> byEquipment = new LambdaQueryWrapper<>();
            byEquipment.eq(AssetCameraInfo::getEquipmentId, target.getEquipmentId());
            if (excludeId != null) byEquipment.ne(AssetCameraInfo::getId, excludeId);
            if (cameraMapper.selectCount(byEquipment) > 0) {
                throw new ServiceException("该设备身份已绑定其他有效摄像头: equipmentId=" + target.getEquipmentId());
            }
        }
    }

    private Long equipmentIdOf(Long assetId) {
        if (assetId == null) return null;
        ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(assetId);
        return link == null ? null : link.getEquipmentId();
    }
}
