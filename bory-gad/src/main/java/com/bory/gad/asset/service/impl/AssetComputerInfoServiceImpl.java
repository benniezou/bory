package com.bory.gad.asset.service.impl;

import com.bory.gad.asset.domain.dto.AssetComputerSaveDTO;
import com.bory.gad.asset.domain.AssetComputerConfigHistory;
import com.bory.gad.asset.domain.AssetComputerInfo;
import com.bory.gad.asset.mapper.AssetComputerConfigHistoryMapper;
import com.bory.gad.asset.mapper.AssetComputerInfoMapper;
import com.bory.gad.asset.service.IAssetComputerInfoService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class AssetComputerInfoServiceImpl implements IAssetComputerInfoService {

    private final AssetComputerInfoMapper computerMapper;
    private final AssetComputerConfigHistoryMapper configHistoryMapper;
    private final ObjectMapper objectMapper;

    public AssetComputerInfoServiceImpl(AssetComputerInfoMapper computerMapper,
                                        AssetComputerConfigHistoryMapper configHistoryMapper,
                                        ObjectMapper objectMapper) {
        this.computerMapper = computerMapper;
        this.configHistoryMapper = configHistoryMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<AssetComputerInfo> listComputers(AssetComputerInfo query) {
        return computerMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetComputerInfo> pageComputers(Page<AssetComputerInfo> page, AssetComputerInfo query) {
        return computerMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetComputerInfo> buildQueryWrapper(AssetComputerInfo query) {
        LambdaQueryWrapper<AssetComputerInfo> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetComputerInfo::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetComputerInfo::getFactoryId, query.getFactoryId());
            if (query.getAssetId() != null) wrapper.eq(AssetComputerInfo::getAssetId, query.getAssetId());
            if (StringUtils.hasText(query.getComputerCode())) wrapper.like(AssetComputerInfo::getComputerCode, query.getComputerCode().trim());
            if (StringUtils.hasText(query.getComputerName())) wrapper.like(AssetComputerInfo::getComputerName, query.getComputerName().trim());
            if (StringUtils.hasText(query.getComputerType())) wrapper.eq(AssetComputerInfo::getComputerType, query.getComputerType().trim());
            if (StringUtils.hasText(query.getIpAddress())) wrapper.eq(AssetComputerInfo::getIpAddress, query.getIpAddress().trim());
            if (StringUtils.hasText(query.getComputerStatus())) wrapper.eq(AssetComputerInfo::getComputerStatus, query.getComputerStatus().trim());
        }
        wrapper.orderByDesc(AssetComputerInfo::getGmtCreate);
        return wrapper;
    }

    @Override
    public AssetComputerInfo getComputerById(Long id) {
        if (id == null) throw new ServiceException("电脑ID不能为空");
        AssetComputerInfo entity = computerMapper.selectById(id);
        if (entity == null) throw new ServiceException("电脑台账不存在: " + id);
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createComputer(AssetComputerSaveDTO dto) {
        if (dto == null || dto.getComputer() == null) throw new ServiceException("电脑台账参数不能为空");
        AssetComputerInfo target = dto.getComputer();
        validateCreate(target);
        checkUniqueConstraints(target, null);

        if (target.getCompanyId() == null) target.setCompanyId(0L);
        if (target.getFactoryId() == null) target.setFactoryId(0L);
        if (!StringUtils.hasText(target.getPlantCode())) target.setPlantCode("");
        if (target.getVersion() == null) target.setVersion(0);

        computerMapper.insert(target);

        AssetComputerConfigHistory initHistory = buildConfigHistory(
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
    public boolean updateComputer(AssetComputerSaveDTO dto) {
        if (dto == null || dto.getComputer() == null || dto.getComputer().getId() == null) {
            throw new ServiceException("更新时电脑ID不能为空");
        }
        AssetComputerInfo incoming = dto.getComputer();
        AssetComputerInfo existing = getComputerById(incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "电脑台账");

        checkUniqueConstraints(incoming, existing.getId());
        Map<String, Object> beforeMap = extractConfigSnapshot(existing);

        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        if (incoming.getAssetId() != null) existing.setAssetId(incoming.getAssetId());
        if (StringUtils.hasText(incoming.getComputerCode())) existing.setComputerCode(incoming.getComputerCode().trim());
        if (incoming.getComputerName() != null) existing.setComputerName(incoming.getComputerName());
        if (StringUtils.hasText(incoming.getComputerType())) existing.setComputerType(incoming.getComputerType().trim());
        existing.setCpuModel(incoming.getCpuModel());
        existing.setMemorySize(incoming.getMemorySize());
        existing.setDiskInfo(incoming.getDiskInfo());
        existing.setGraphicsCard(incoming.getGraphicsCard());
        existing.setMotherboard(incoming.getMotherboard());
        existing.setOperatingSystem(incoming.getOperatingSystem());
        existing.setIpAddress(incoming.getIpAddress());
        existing.setMacAddress(incoming.getMacAddress());
        existing.setComputerUser(incoming.getComputerUser());
        existing.setComputerLocation(incoming.getComputerLocation());
        existing.setInstallDate(incoming.getInstallDate());
        existing.setAntivirusStatus(incoming.getAntivirusStatus());
        if (StringUtils.hasText(incoming.getComputerStatus())) existing.setComputerStatus(incoming.getComputerStatus().trim());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(computerMapper.updateById(existing), "电脑台账");

        Map<String, Object> afterMap = extractConfigSnapshot(existing);
        if (!Objects.equals(beforeMap, afterMap)) {
            AssetComputerConfigHistory history = buildConfigHistory(
                    existing,
                    beforeMap,
                    afterMap,
                    StringUtils.hasText(dto.getChangeReason()) ? dto.getChangeReason().trim() : "台账配置变更",
                    dto.getOperatorId()
            );
            configHistoryMapper.insert(history);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteComputers(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除电脑ID列表不能为空");
        return computerMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    public List<AssetComputerConfigHistory> listConfigHistory(Long computerId) {
        if (computerId == null) throw new ServiceException("电脑ID不能为空");
        LambdaQueryWrapper<AssetComputerConfigHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetComputerConfigHistory::getComputerId, computerId)
                .orderByDesc(AssetComputerConfigHistory::getChangeTime)
                .orderByDesc(AssetComputerConfigHistory::getId);
        return configHistoryMapper.selectList(wrapper);
    }

    private void validateCreate(AssetComputerInfo target) {
        if (target.getAssetId() == null) throw new ServiceException("关联资产ID不能为空");
        if (!StringUtils.hasText(target.getComputerCode())) throw new ServiceException("电脑编号不能为空");
        if (!StringUtils.hasText(target.getComputerType())) throw new ServiceException("电脑类型不能为空");
        if (!StringUtils.hasText(target.getComputerStatus())) throw new ServiceException("电脑状态不能为空");
    }

    private void checkUniqueConstraints(AssetComputerInfo target, Long excludeId) {
        LambdaQueryWrapper<AssetComputerInfo> byAsset = new LambdaQueryWrapper<>();
        byAsset.eq(AssetComputerInfo::getAssetId, target.getAssetId());
        if (excludeId != null) byAsset.ne(AssetComputerInfo::getId, excludeId);
        if (computerMapper.selectCount(byAsset) > 0) {
            throw new ServiceException("该资产已绑定其他有效电脑台账: assetId=" + target.getAssetId());
        }

        if (StringUtils.hasText(target.getComputerCode())) {
            LambdaQueryWrapper<AssetComputerInfo> byCode = new LambdaQueryWrapper<>();
            byCode.eq(AssetComputerInfo::getComputerCode, target.getComputerCode().trim());
            if (excludeId != null) byCode.ne(AssetComputerInfo::getId, excludeId);
            if (computerMapper.selectCount(byCode) > 0) {
                throw new ServiceException("电脑编号已存在: " + target.getComputerCode());
            }
        }
    }

    private Map<String, Object> extractConfigSnapshot(AssetComputerInfo info) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("computerName", info.getComputerName());
        map.put("computerType", info.getComputerType());
        map.put("cpuModel", info.getCpuModel());
        map.put("memorySize", info.getMemorySize());
        map.put("diskInfo", info.getDiskInfo());
        map.put("graphicsCard", info.getGraphicsCard());
        map.put("motherboard", info.getMotherboard());
        map.put("operatingSystem", info.getOperatingSystem());
        map.put("ipAddress", info.getIpAddress());
        map.put("macAddress", info.getMacAddress());
        map.put("computerUser", info.getComputerUser());
        map.put("computerLocation", info.getComputerLocation());
        map.put("antivirusStatus", info.getAntivirusStatus());
        map.put("computerStatus", info.getComputerStatus());
        return map;
    }

    private AssetComputerConfigHistory buildConfigHistory(AssetComputerInfo info,
                                                         Map<String, Object> beforeMap,
                                                         Map<String, Object> afterMap,
                                                         String changeReason,
                                                         Long operatorId) {
        AssetComputerConfigHistory history = new AssetComputerConfigHistory();
        history.setCompanyId(info.getCompanyId());
        history.setFactoryId(info.getFactoryId());
        history.setPlantCode(info.getPlantCode());
        history.setComputerId(info.getId());
        history.setChangeTime(LocalDateTime.now());
        history.setBeforeConfig(beforeMap == null ? null : toJson(beforeMap));
        history.setAfterConfig(toJson(afterMap));
        history.setChangeReason(changeReason);
        history.setOperatorId(operatorId);
        history.setVersion(0);
        return history;
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JacksonException e) {
            throw new ServiceException("序列化配置快照失败");
        }
    }
}
