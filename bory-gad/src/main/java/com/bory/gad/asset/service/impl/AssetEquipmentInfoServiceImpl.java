package com.bory.gad.asset.service.impl;

import com.bory.gad.asset.domain.dto.AssetEquipmentBundleDTO;
import com.bory.gad.asset.domain.AssetEquipmentInfo;
import com.bory.gad.asset.domain.AssetEquipmentInspectionBinding;
import com.bory.gad.asset.domain.AssetEquipmentProductRelation;
import com.bory.gad.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.gad.asset.mapper.AssetEquipmentInspectionBindingMapper;
import com.bory.gad.asset.mapper.AssetEquipmentProductRelationMapper;
import com.bory.gad.asset.service.IAssetEquipmentInfoService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class AssetEquipmentInfoServiceImpl implements IAssetEquipmentInfoService {

    private final AssetEquipmentInfoMapper equipmentMapper;
    private final AssetEquipmentInspectionBindingMapper bindingMapper;
    private final AssetEquipmentProductRelationMapper relationMapper;

    public AssetEquipmentInfoServiceImpl(AssetEquipmentInfoMapper equipmentMapper,
                                         AssetEquipmentInspectionBindingMapper bindingMapper,
                                         AssetEquipmentProductRelationMapper relationMapper) {
        this.equipmentMapper = equipmentMapper;
        this.bindingMapper = bindingMapper;
        this.relationMapper = relationMapper;
    }

    @Override
    public List<AssetEquipmentInfo> listEquipments(AssetEquipmentInfo query) {
        return equipmentMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetEquipmentInfo> pageEquipments(Page<AssetEquipmentInfo> page, AssetEquipmentInfo query) {
        return equipmentMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetEquipmentInfo> buildQueryWrapper(AssetEquipmentInfo query) {
        LambdaQueryWrapper<AssetEquipmentInfo> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetEquipmentInfo::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetEquipmentInfo::getFactoryId, query.getFactoryId());
            if (query.getAssetId() != null) wrapper.eq(AssetEquipmentInfo::getAssetId, query.getAssetId());
            if (StringUtils.hasText(query.getEquipmentCode())) wrapper.like(AssetEquipmentInfo::getEquipmentCode, query.getEquipmentCode().trim());
            if (StringUtils.hasText(query.getEquipmentName())) wrapper.like(AssetEquipmentInfo::getEquipmentName, query.getEquipmentName().trim());
            if (StringUtils.hasText(query.getEquipmentType())) wrapper.eq(AssetEquipmentInfo::getEquipmentType, query.getEquipmentType().trim());
            if (query.getWorkshopId() != null) wrapper.eq(AssetEquipmentInfo::getWorkshopId, query.getWorkshopId());
            if (query.getProductionLineId() != null) wrapper.eq(AssetEquipmentInfo::getProductionLineId, query.getProductionLineId());
            if (query.getWorkcenterId() != null) wrapper.eq(AssetEquipmentInfo::getWorkcenterId, query.getWorkcenterId());
            if (StringUtils.hasText(query.getEquipmentStatus())) wrapper.eq(AssetEquipmentInfo::getEquipmentStatus, query.getEquipmentStatus().trim());
        }
        wrapper.orderByDesc(AssetEquipmentInfo::getGmtCreate);
        return wrapper;
    }

    @Override
    public AssetEquipmentInfo getEquipmentById(Long id) {
        if (id == null) throw new ServiceException("生产设备ID不能为空");
        AssetEquipmentInfo entity = equipmentMapper.selectById(id);
        if (entity == null) throw new ServiceException("生产设备台账不存在: " + id);
        return entity;
    }

    @Override
    public AssetEquipmentBundleDTO getEquipmentBundle(Long id) {
        AssetEquipmentInfo equipment = getEquipmentById(id);
        AssetEquipmentBundleDTO bundle = new AssetEquipmentBundleDTO();
        bundle.setEquipment(equipment);
        bundle.setInspectionBindings(listInspectionBindings(id));
        bundle.setProductRelations(listProductRelations(id));
        return bundle;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createEquipment(AssetEquipmentBundleDTO dto) {
        if (dto == null || dto.getEquipment() == null) throw new ServiceException("生产设备参数不能为空");
        AssetEquipmentInfo target = dto.getEquipment();
        validateCreate(target);
        checkUniqueConstraints(target, null);

        if (target.getCompanyId() == null) target.setCompanyId(0L);
        if (target.getFactoryId() == null) target.setFactoryId(0L);
        if (!StringUtils.hasText(target.getPlantCode())) target.setPlantCode("");
        target.setEquipmentCode(target.getEquipmentCode().trim());
        target.setEquipmentName(target.getEquipmentName().trim());
        target.setEquipmentStatus(target.getEquipmentStatus().trim());
        if (target.getVersion() == null) target.setVersion(0);

        equipmentMapper.insert(target);

        if (dto.getInspectionBindings() != null) {
            for (AssetEquipmentInspectionBinding binding : dto.getInspectionBindings()) {
                binding.setId(null);
                binding.setEquipmentId(target.getId());
                binding.setCompanyId(target.getCompanyId());
                binding.setFactoryId(target.getFactoryId());
                binding.setPlantCode(target.getPlantCode());
                saveInspectionBinding(binding);
            }
        }
        if (dto.getProductRelations() != null) {
            for (AssetEquipmentProductRelation rel : dto.getProductRelations()) {
                rel.setId(null);
                rel.setEquipmentId(target.getId());
                rel.setCompanyId(target.getCompanyId());
                rel.setFactoryId(target.getFactoryId());
                rel.setPlantCode(target.getPlantCode());
                saveProductRelation(rel);
            }
        }
        return target.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateEquipment(AssetEquipmentBundleDTO dto) {
        if (dto == null || dto.getEquipment() == null || dto.getEquipment().getId() == null) {
            throw new ServiceException("更新时生产设备ID不能为空");
        }
        AssetEquipmentInfo incoming = dto.getEquipment();
        AssetEquipmentInfo existing = getEquipmentById(incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "生产设备台账");

        checkUniqueConstraints(incoming, existing.getId());

        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        if (incoming.getAssetId() != null) existing.setAssetId(incoming.getAssetId());
        if (StringUtils.hasText(incoming.getEquipmentCode())) existing.setEquipmentCode(incoming.getEquipmentCode().trim());
        if (StringUtils.hasText(incoming.getEquipmentName())) existing.setEquipmentName(incoming.getEquipmentName().trim());
        existing.setEquipmentType(incoming.getEquipmentType());
        existing.setEquipmentModel(incoming.getEquipmentModel());
        existing.setManufacturer(incoming.getManufacturer());
        existing.setSerialNumber(incoming.getSerialNumber());
        existing.setWorkshopId(incoming.getWorkshopId());
        existing.setProductionLineId(incoming.getProductionLineId());
        existing.setWorkcenterId(incoming.getWorkcenterId());
        existing.setRatedPower(incoming.getRatedPower());
        existing.setVoltageSpec(incoming.getVoltageSpec());
        existing.setCapacitySpec(incoming.getCapacitySpec());
        existing.setKeyParameters(incoming.getKeyParameters());
        if (StringUtils.hasText(incoming.getEquipmentStatus())) existing.setEquipmentStatus(incoming.getEquipmentStatus().trim());
        existing.setCommissionDate(incoming.getCommissionDate());
        existing.setResponsibleUserId(incoming.getResponsibleUserId());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(equipmentMapper.updateById(existing), "生产设备台账");

        if (dto.getInspectionBindings() != null) {
            bindingMapper.delete(new LambdaQueryWrapper<AssetEquipmentInspectionBinding>()
                    .eq(AssetEquipmentInspectionBinding::getEquipmentId, existing.getId()));
            for (AssetEquipmentInspectionBinding binding : dto.getInspectionBindings()) {
                binding.setId(null);
                binding.setEquipmentId(existing.getId());
                binding.setCompanyId(existing.getCompanyId());
                binding.setFactoryId(existing.getFactoryId());
                binding.setPlantCode(existing.getPlantCode());
                saveInspectionBinding(binding);
            }
        }

        if (dto.getProductRelations() != null) {
            relationMapper.delete(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
                    .eq(AssetEquipmentProductRelation::getEquipmentId, existing.getId()));
            for (AssetEquipmentProductRelation rel : dto.getProductRelations()) {
                rel.setId(null);
                rel.setEquipmentId(existing.getId());
                rel.setCompanyId(existing.getCompanyId());
                rel.setFactoryId(existing.getFactoryId());
                rel.setPlantCode(existing.getPlantCode());
                saveProductRelation(rel);
            }
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteEquipments(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除生产设备ID列表不能为空");
        for (Long equipmentId : ids) {
            bindingMapper.delete(new LambdaQueryWrapper<AssetEquipmentInspectionBinding>()
                    .eq(AssetEquipmentInspectionBinding::getEquipmentId, equipmentId));
            relationMapper.delete(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
                    .eq(AssetEquipmentProductRelation::getEquipmentId, equipmentId));
        }
        return equipmentMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    public List<AssetEquipmentInspectionBinding> listInspectionBindings(Long equipmentId) {
        if (equipmentId == null) throw new ServiceException("生产设备ID不能为空");
        return bindingMapper.selectList(new LambdaQueryWrapper<AssetEquipmentInspectionBinding>()
                .eq(AssetEquipmentInspectionBinding::getEquipmentId, equipmentId)
                .orderByDesc(AssetEquipmentInspectionBinding::getDefaultFlag)
                .orderByAsc(AssetEquipmentInspectionBinding::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveInspectionBinding(AssetEquipmentInspectionBinding binding) {
        if (binding == null || binding.getEquipmentId() == null || binding.getTemplateId() == null) {
            throw new ServiceException("设备ID与点检模板ID不能为空");
        }
        AssetEquipmentInfo equipment = getEquipmentById(binding.getEquipmentId());
        if (binding.getCompanyId() == null) binding.setCompanyId(equipment.getCompanyId());
        if (binding.getFactoryId() == null) binding.setFactoryId(equipment.getFactoryId());
        if (!StringUtils.hasText(binding.getPlantCode())) binding.setPlantCode(equipment.getPlantCode());
        if (binding.getDefaultFlag() == null) binding.setDefaultFlag(0);
        if (binding.getStatus() == null) binding.setStatus(1);

        if (Integer.valueOf(1).equals(binding.getDefaultFlag())) {
            LambdaUpdateWrapper<AssetEquipmentInspectionBinding> clearDefault = new LambdaUpdateWrapper<>();
            clearDefault.eq(AssetEquipmentInspectionBinding::getEquipmentId, binding.getEquipmentId())
                    .set(AssetEquipmentInspectionBinding::getDefaultFlag, 0);
            if (binding.getId() != null) {
                clearDefault.ne(AssetEquipmentInspectionBinding::getId, binding.getId());
            }
            bindingMapper.update(null, clearDefault);
        }

        if (binding.getId() == null) {
            if (binding.getVersion() == null) binding.setVersion(0);
            bindingMapper.insert(binding);
        } else {
            bindingMapper.updateById(binding);
        }
        return binding.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteInspectionBindings(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除绑定ID列表不能为空");
        return bindingMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    public List<AssetEquipmentProductRelation> listProductRelations(Long equipmentId) {
        if (equipmentId == null) throw new ServiceException("生产设备ID不能为空");
        return relationMapper.selectList(new LambdaQueryWrapper<AssetEquipmentProductRelation>()
                .eq(AssetEquipmentProductRelation::getEquipmentId, equipmentId)
                .orderByAsc(AssetEquipmentProductRelation::getPriorityLevel)
                .orderByAsc(AssetEquipmentProductRelation::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveProductRelation(AssetEquipmentProductRelation relation) {
        if (relation == null || relation.getEquipmentId() == null || relation.getProductId() == null) {
            throw new ServiceException("设备ID与产品ID不能为空");
        }
        AssetEquipmentInfo equipment = getEquipmentById(relation.getEquipmentId());
        if (relation.getCompanyId() == null) relation.setCompanyId(equipment.getCompanyId());
        if (relation.getFactoryId() == null) relation.setFactoryId(equipment.getFactoryId());
        if (!StringUtils.hasText(relation.getPlantCode())) relation.setPlantCode(equipment.getPlantCode());
        if (relation.getPriorityLevel() == null) relation.setPriorityLevel(10);
        if (relation.getStatus() == null) relation.setStatus(1);

        if (relation.getId() == null) {
            if (relation.getVersion() == null) relation.setVersion(0);
            relationMapper.insert(relation);
        } else {
            relationMapper.updateById(relation);
        }
        return relation.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteProductRelations(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除设备产品映射ID列表不能为空");
        return relationMapper.deleteBatchIds(ids) > 0;
    }

    private void validateCreate(AssetEquipmentInfo target) {
        if (target.getAssetId() == null) throw new ServiceException("关联资产ID不能为空");
        if (!StringUtils.hasText(target.getEquipmentCode())) throw new ServiceException("设备编号不能为空");
        if (!StringUtils.hasText(target.getEquipmentName())) throw new ServiceException("设备名称不能为空");
        if (!StringUtils.hasText(target.getEquipmentStatus())) throw new ServiceException("设备状态不能为空");
    }

    private void checkUniqueConstraints(AssetEquipmentInfo target, Long excludeId) {
        if (target.getAssetId() != null) {
            LambdaQueryWrapper<AssetEquipmentInfo> byAsset = new LambdaQueryWrapper<>();
            byAsset.eq(AssetEquipmentInfo::getAssetId, target.getAssetId());
            if (excludeId != null) byAsset.ne(AssetEquipmentInfo::getId, excludeId);
            if (equipmentMapper.selectCount(byAsset) > 0) {
                throw new ServiceException("该资产已绑定其他有效生产设备台账: assetId=" + target.getAssetId());
            }
        }
        if (StringUtils.hasText(target.getEquipmentCode())) {
            LambdaQueryWrapper<AssetEquipmentInfo> byCode = new LambdaQueryWrapper<>();
            byCode.eq(AssetEquipmentInfo::getEquipmentCode, target.getEquipmentCode().trim());
            if (excludeId != null) byCode.ne(AssetEquipmentInfo::getId, excludeId);
            if (equipmentMapper.selectCount(byCode) > 0) {
                throw new ServiceException("生产设备编号已存在: " + target.getEquipmentCode());
            }
        }
    }
}
