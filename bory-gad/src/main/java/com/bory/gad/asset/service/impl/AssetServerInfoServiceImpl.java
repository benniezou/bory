package com.bory.gad.asset.service.impl;

import com.bory.gad.asset.domain.dto.AssetServerSaveDTO;
import com.bory.gad.asset.domain.AssetServerConfigHistory;
import com.bory.gad.asset.domain.AssetServerDisk;
import com.bory.gad.asset.domain.AssetServerInfo;
import com.bory.gad.asset.domain.AssetServerNetwork;
import com.bory.gad.asset.domain.AssetServerService;
import com.bory.gad.asset.domain.vo.ItEquipmentLinkVO;
import com.bory.gad.asset.mapper.AssetEquipmentLinkMapper;
import com.bory.gad.asset.mapper.AssetServerConfigHistoryMapper;
import com.bory.gad.asset.mapper.AssetServerDiskMapper;
import com.bory.gad.asset.mapper.AssetServerInfoMapper;
import com.bory.gad.asset.mapper.AssetServerNetworkMapper;
import com.bory.gad.asset.mapper.AssetServerServiceMapper;
import com.bory.gad.asset.service.IAssetServerInfoService;
import com.bory.gad.asset.service.impl.support.AssetDeviceCodeSupport;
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
import java.util.Map;
import java.util.Objects;

@Service
public class AssetServerInfoServiceImpl implements IAssetServerInfoService {

    private final AssetServerInfoMapper serverMapper;
    private final AssetServerConfigHistoryMapper configHistoryMapper;
    private final AssetServerDiskMapper diskMapper;
    private final AssetServerNetworkMapper networkMapper;
    private final AssetServerServiceMapper serviceMapper;
    private final AssetEquipmentLinkMapper equipmentLinkMapper;
    private final AssetConfigSnapshotSupport snapshotSupport;
    private final AssetDeviceCodeSupport deviceCodeSupport;

    public AssetServerInfoServiceImpl(AssetServerInfoMapper serverMapper,
                                      AssetServerConfigHistoryMapper configHistoryMapper,
                                      AssetServerDiskMapper diskMapper,
                                      AssetServerNetworkMapper networkMapper,
                                      AssetServerServiceMapper serviceMapper,
                                      AssetEquipmentLinkMapper equipmentLinkMapper,
                                      AssetConfigSnapshotSupport snapshotSupport,
                                      AssetDeviceCodeSupport deviceCodeSupport) {
        this.serverMapper = serverMapper;
        this.configHistoryMapper = configHistoryMapper;
        this.diskMapper = diskMapper;
        this.networkMapper = networkMapper;
        this.serviceMapper = serviceMapper;
        this.equipmentLinkMapper = equipmentLinkMapper;
        this.snapshotSupport = snapshotSupport;
        this.deviceCodeSupport = deviceCodeSupport;
    }

    @Override
    public List<AssetServerInfo> listServers(AssetServerInfo query) {
        return serverMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetServerInfo> pageServers(Page<AssetServerInfo> page, AssetServerInfo query) {
        return serverMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetServerInfo> buildQueryWrapper(AssetServerInfo query) {
        LambdaQueryWrapper<AssetServerInfo> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetServerInfo::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetServerInfo::getFactoryId, query.getFactoryId());
            if (query.getAssetId() != null) wrapper.eq(AssetServerInfo::getAssetId, query.getAssetId());
            if (StringUtils.hasText(query.getServerCode())) wrapper.like(AssetServerInfo::getServerCode, query.getServerCode().trim());
            if (StringUtils.hasText(query.getServerName())) wrapper.like(AssetServerInfo::getServerName, query.getServerName().trim());
            if (StringUtils.hasText(query.getServerType())) wrapper.eq(AssetServerInfo::getServerType, query.getServerType().trim());
            if (StringUtils.hasText(query.getIpAddress())) wrapper.eq(AssetServerInfo::getIpAddress, query.getIpAddress().trim());
            if (StringUtils.hasText(query.getHostname())) wrapper.like(AssetServerInfo::getHostname, query.getHostname().trim());
            if (StringUtils.hasText(query.getServiceStatus())) wrapper.eq(AssetServerInfo::getServiceStatus, query.getServiceStatus().trim());
        }
        wrapper.orderByDesc(AssetServerInfo::getGmtCreate);
        return wrapper;
    }

    @Override
    public AssetServerInfo getServerById(Long id) {
        if (id == null) throw new ServiceException("服务器ID不能为空");
        AssetServerInfo entity = serverMapper.selectById(id);
        if (entity == null) throw new ServiceException("服务器台账不存在: " + id);
        return entity;
    }

    @Override
    public AssetServerSaveDTO getServerBundle(Long id) {
        AssetServerInfo server = getServerById(id);
        AssetServerSaveDTO bundle = new AssetServerSaveDTO();
        bundle.setServer(server);
        bundle.setDisks(listDisks(id));
        bundle.setNetworks(listNetworks(id));
        bundle.setServices(listServices(id));
        return bundle;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createServer(AssetServerSaveDTO dto) {
        if (dto == null || dto.getServer() == null) throw new ServiceException("服务器台账参数不能为空");
        AssetServerInfo target = dto.getServer();
        ItEquipmentLinkVO link = target.getAssetId() == null ? null : equipmentLinkMapper.selectByAssetId(target.getAssetId());
        if (target.getAssetId() != null) {
            target.setEquipmentId(link == null ? null : link.getEquipmentId());
        }
        validateCreate(target);
        checkUniqueConstraints(target, null);

        if (target.getCompanyId() == null) target.setCompanyId(link != null && link.getCompanyId() != null ? link.getCompanyId() : 0L);
        if (target.getFactoryId() == null) target.setFactoryId(link != null && link.getFactoryId() != null ? link.getFactoryId() : 0L);
        if (!StringUtils.hasText(target.getPlantCode())) target.setPlantCode(link != null && link.getPlantCode() != null ? link.getPlantCode() : "");
        if (target.getVersion() == null) target.setVersion(0);
        target.setDeviceCode(deviceCodeSupport.ensure(target.getDeviceCode()));

        serverMapper.insert(target);

        if (dto.getDisks() != null) saveDisks(target, dto.getDisks());
        if (dto.getNetworks() != null) saveNetworks(target, dto.getNetworks());
        if (dto.getServices() != null) saveServices(target, dto.getServices());

        AssetServerConfigHistory initHistory = buildConfigHistory(
                target,
                null,
                extractConfigSnapshot(target),
                StringUtils.hasText(dto.getChangeReason()) ? dto.getChangeReason().trim() : "初始建档配置",
                dto.getOperatorId()
        );
        configHistoryMapper.insert(initHistory);
        return target.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateServer(AssetServerSaveDTO dto) {
        if (dto == null || dto.getServer() == null || dto.getServer().getId() == null) {
            throw new ServiceException("更新时服务器ID不能为空");
        }
        AssetServerInfo incoming = dto.getServer();
        AssetServerInfo existing = getServerById(incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "服务器台账");

        checkUniqueConstraints(incoming, existing.getId());
        Map<String, Object> beforeMap = extractConfigSnapshot(existing);

        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        if (incoming.getAssetId() != null) existing.setAssetId(incoming.getAssetId());
        if (existing.getAssetId() != null) {
            ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(existing.getAssetId());
            existing.setEquipmentId(link == null ? null : link.getEquipmentId());
        } else if (incoming.getEquipmentId() != null) {
            existing.setEquipmentId(incoming.getEquipmentId());
        }
        if (StringUtils.hasText(incoming.getServerCode())) existing.setServerCode(incoming.getServerCode().trim());
        if (StringUtils.hasText(incoming.getServerName())) existing.setServerName(incoming.getServerName().trim());
        if (StringUtils.hasText(incoming.getServerType())) existing.setServerType(incoming.getServerType().trim());
        existing.setHostServerId(incoming.getHostServerId());
        existing.setManufacturer(incoming.getManufacturer());
        existing.setServerModel(incoming.getServerModel());
        existing.setCpuModel(incoming.getCpuModel());
        existing.setCpuCores(incoming.getCpuCores());
        existing.setMemorySize(incoming.getMemorySize());
        existing.setDiskConfig(incoming.getDiskConfig());
        existing.setOperatingSystem(incoming.getOperatingSystem());
        existing.setIpAddress(incoming.getIpAddress());
        existing.setManagementIp(incoming.getManagementIp());
        existing.setHostname(incoming.getHostname());
        existing.setRackLocation(incoming.getRackLocation());
        existing.setServerPurpose(incoming.getServerPurpose());
        if (StringUtils.hasText(incoming.getServiceStatus())) existing.setServiceStatus(incoming.getServiceStatus().trim());
        existing.setOnlineDate(incoming.getOnlineDate());
        existing.setWarrantyEndDate(incoming.getWarrantyEndDate());
        existing.setFormFactor(incoming.getFormFactor());
        existing.setRackUnits(incoming.getRackUnits());
        existing.setChassisNo(incoming.getChassisNo());
        existing.setCabinetAssetId(incoming.getCabinetAssetId());
        existing.setCabinetNo(incoming.getCabinetNo());
        existing.setStartU(incoming.getStartU());
        existing.setEndU(incoming.getEndU());
        existing.setBusinessSystem(incoming.getBusinessSystem());
        existing.setEnvType(incoming.getEnvType());
        existing.setCriticalityLevel(incoming.getCriticalityLevel());
        existing.setSaOwnerId(incoming.getSaOwnerId());
        existing.setSaOwnerName(incoming.getSaOwnerName());
        existing.setAppOwnerId(incoming.getAppOwnerId());
        existing.setAppOwnerName(incoming.getAppOwnerName());
        existing.setBackupOwnerName(incoming.getBackupOwnerName());
        existing.setCpuSockets(incoming.getCpuSockets());
        existing.setCpuTotalCores(incoming.getCpuTotalCores());
        existing.setMemoryGb(incoming.getMemoryGb());
        existing.setMemoryDetail(incoming.getMemoryDetail());
        existing.setStorageRaidConfig(incoming.getStorageRaidConfig());
        existing.setNetworkConfig(incoming.getNetworkConfig());
        existing.setPowerConfig(incoming.getPowerConfig());
        existing.setBusinessIp(incoming.getBusinessIp());
        existing.setOobMgmtIp(incoming.getOobMgmtIp());
        existing.setOobMgmtUrl(incoming.getOobMgmtUrl());
        existing.setOsHypervisor(incoming.getOsHypervisor());
        existing.setMonitorAgentStatus(incoming.getMonitorAgentStatus());
        existing.setWarrantyLevel(incoming.getWarrantyLevel());
        existing.setKeySpareParts(incoming.getKeySpareParts());
        existing.setRunStatus(incoming.getRunStatus());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(serverMapper.updateById(existing), "服务器台账");

        if (dto.getDisks() != null) {
            LambdaQueryWrapper<AssetServerDisk> delDisk = new LambdaQueryWrapper<>();
            delDisk.eq(AssetServerDisk::getServerId, existing.getId());
            diskMapper.delete(delDisk);
            saveDisks(existing, dto.getDisks());
        }
        if (dto.getNetworks() != null) {
            LambdaQueryWrapper<AssetServerNetwork> delNet = new LambdaQueryWrapper<>();
            delNet.eq(AssetServerNetwork::getServerId, existing.getId());
            networkMapper.delete(delNet);
            saveNetworks(existing, dto.getNetworks());
        }
        if (dto.getServices() != null) {
            LambdaQueryWrapper<AssetServerService> delSvc = new LambdaQueryWrapper<>();
            delSvc.eq(AssetServerService::getServerId, existing.getId());
            serviceMapper.delete(delSvc);
            saveServices(existing, dto.getServices());
        }

        Map<String, Object> afterMap = extractConfigSnapshot(existing);
        if (!Objects.equals(beforeMap, afterMap)) {
            AssetServerConfigHistory history = buildConfigHistory(
                    existing,
                    beforeMap,
                    afterMap,
                    StringUtils.hasText(dto.getChangeReason()) ? dto.getChangeReason().trim() : "服务器配置变更",
                    dto.getOperatorId()
            );
            configHistoryMapper.insert(history);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteServers(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除服务器ID列表不能为空");
        for (Long serverId : ids) {
            LambdaQueryWrapper<AssetServerDisk> delDisk = new LambdaQueryWrapper<>();
            delDisk.eq(AssetServerDisk::getServerId, serverId);
            diskMapper.delete(delDisk);

            LambdaQueryWrapper<AssetServerNetwork> delNet = new LambdaQueryWrapper<>();
            delNet.eq(AssetServerNetwork::getServerId, serverId);
            networkMapper.delete(delNet);

            LambdaQueryWrapper<AssetServerService> delSvc = new LambdaQueryWrapper<>();
            delSvc.eq(AssetServerService::getServerId, serverId);
            serviceMapper.delete(delSvc);
        }
        return serverMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    public List<AssetServerConfigHistory> listConfigHistory(Long serverId) {
        if (serverId == null) throw new ServiceException("服务器ID不能为空");
        LambdaQueryWrapper<AssetServerConfigHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetServerConfigHistory::getServerId, serverId)
                .orderByDesc(AssetServerConfigHistory::getChangeTime)
                .orderByDesc(AssetServerConfigHistory::getId);
        return configHistoryMapper.selectList(wrapper);
    }

    @Override
    public List<AssetServerDisk> listDisks(Long serverId) {
        if (serverId == null) throw new ServiceException("服务器ID不能为空");
        return diskMapper.selectList(new LambdaQueryWrapper<AssetServerDisk>()
                .eq(AssetServerDisk::getServerId, serverId)
                .orderByAsc(AssetServerDisk::getId));
    }

    @Override
    public List<AssetServerNetwork> listNetworks(Long serverId) {
        if (serverId == null) throw new ServiceException("服务器ID不能为空");
        return networkMapper.selectList(new LambdaQueryWrapper<AssetServerNetwork>()
                .eq(AssetServerNetwork::getServerId, serverId)
                .orderByAsc(AssetServerNetwork::getId));
    }

    @Override
    public List<AssetServerService> listServices(Long serverId) {
        if (serverId == null) throw new ServiceException("服务器ID不能为空");
        return serviceMapper.selectList(new LambdaQueryWrapper<AssetServerService>()
                .eq(AssetServerService::getServerId, serverId)
                .orderByAsc(AssetServerService::getId));
    }

    private void saveDisks(AssetServerInfo server, List<AssetServerDisk> disks) {
        for (AssetServerDisk disk : disks) {
            if (disk == null || !StringUtils.hasText(disk.getDiskName())) {
                throw new ServiceException("服务器磁盘名称不能为空");
            }
            disk.setId(null);
            disk.setCompanyId(server.getCompanyId());
            disk.setFactoryId(server.getFactoryId());
            disk.setPlantCode(server.getPlantCode());
            disk.setServerId(server.getId());
            disk.setDiskName(disk.getDiskName().trim());
            if (disk.getVersion() == null) disk.setVersion(0);
            diskMapper.insert(disk);
        }
    }

    private void saveNetworks(AssetServerInfo server, List<AssetServerNetwork> networks) {
        for (AssetServerNetwork net : networks) {
            if (net == null || !StringUtils.hasText(net.getIpAddress())) {
                throw new ServiceException("服务器网卡IP地址不能为空");
            }
            net.setId(null);
            net.setCompanyId(server.getCompanyId());
            net.setFactoryId(server.getFactoryId());
            net.setPlantCode(server.getPlantCode());
            net.setServerId(server.getId());
            net.setIpAddress(net.getIpAddress().trim());
            if (net.getVersion() == null) net.setVersion(0);
            networkMapper.insert(net);
        }
    }

    private void saveServices(AssetServerInfo server, List<AssetServerService> services) {
        for (AssetServerService svc : services) {
            if (svc == null || !StringUtils.hasText(svc.getServiceName())) {
                throw new ServiceException("服务器服务名称不能为空");
            }
            svc.setId(null);
            svc.setCompanyId(server.getCompanyId());
            svc.setFactoryId(server.getFactoryId());
            svc.setPlantCode(server.getPlantCode());
            svc.setServerId(server.getId());
            svc.setServiceName(svc.getServiceName().trim());
            if (svc.getVersion() == null) svc.setVersion(0);
            serviceMapper.insert(svc);
        }
    }

    private void validateCreate(AssetServerInfo target) {
        if (target.getAssetId() == null) throw new ServiceException("关联资产ID不能为空");
        if (!StringUtils.hasText(target.getServerCode())) throw new ServiceException("服务器编号不能为空");
        if (!StringUtils.hasText(target.getServerName())) throw new ServiceException("服务器名称不能为空");
        if (!StringUtils.hasText(target.getServerType())) throw new ServiceException("服务器类型不能为空");
        if (!StringUtils.hasText(target.getServiceStatus())) throw new ServiceException("整机服务状态不能为空");
    }

    private void checkUniqueConstraints(AssetServerInfo target, Long excludeId) {
        if (target.getAssetId() != null) {
            LambdaQueryWrapper<AssetServerInfo> byAsset = new LambdaQueryWrapper<>();
            byAsset.eq(AssetServerInfo::getAssetId, target.getAssetId());
            if (excludeId != null) byAsset.ne(AssetServerInfo::getId, excludeId);
            if (serverMapper.selectCount(byAsset) > 0) {
                throw new ServiceException("该资产已绑定其他有效服务器台账: assetId=" + target.getAssetId());
            }
        }

        if (target.getEquipmentId() != null) {
            LambdaQueryWrapper<AssetServerInfo> byEquipment = new LambdaQueryWrapper<>();
            byEquipment.eq(AssetServerInfo::getEquipmentId, target.getEquipmentId());
            if (excludeId != null) byEquipment.ne(AssetServerInfo::getId, excludeId);
            if (serverMapper.selectCount(byEquipment) > 0) {
                throw new ServiceException("该设备身份已绑定其他有效服务器台账: equipmentId=" + target.getEquipmentId());
            }
        }

        if (StringUtils.hasText(target.getServerCode())) {
            LambdaQueryWrapper<AssetServerInfo> byCode = new LambdaQueryWrapper<>();
            byCode.eq(AssetServerInfo::getServerCode, target.getServerCode().trim());
            if (excludeId != null) byCode.ne(AssetServerInfo::getId, excludeId);
            if (serverMapper.selectCount(byCode) > 0) {
                throw new ServiceException("服务器编号已存在: " + target.getServerCode());
            }
        }
    }

    private Map<String, Object> extractConfigSnapshot(AssetServerInfo info) {
        return snapshotSupport.server(info);
    }

    private AssetServerConfigHistory buildConfigHistory(AssetServerInfo info,
                                                       Map<String, Object> beforeMap,
                                                       Map<String, Object> afterMap,
                                                       String changeReason,
                                                       Long operatorId) {
        AssetServerConfigHistory history = new AssetServerConfigHistory();
        history.setCompanyId(info.getCompanyId());
        history.setFactoryId(info.getFactoryId());
        history.setPlantCode(info.getPlantCode());
        history.setServerId(info.getId());
        history.setChangeTime(LocalDateTime.now());
        history.setBeforeConfig(beforeMap == null ? null : snapshotSupport.toJson(beforeMap));
        history.setAfterConfig(snapshotSupport.toJson(afterMap));
        history.setChangeReason(changeReason);
        history.setOperatorId(operatorId);
        history.setVersion(0);
        return history;
    }
}
