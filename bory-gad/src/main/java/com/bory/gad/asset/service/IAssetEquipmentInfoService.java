package com.bory.gad.asset.service;

import com.bory.gad.asset.domain.dto.AssetEquipmentBundleDTO;
import com.bory.gad.asset.domain.AssetEquipmentInfo;
import com.bory.gad.asset.domain.AssetEquipmentInspectionBinding;
import com.bory.gad.asset.domain.AssetEquipmentProductRelation;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 生产设备台账 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetEquipmentInfoService {
    List<AssetEquipmentInfo> listEquipments(AssetEquipmentInfo query);
    IPage<AssetEquipmentInfo> pageEquipments(Page<AssetEquipmentInfo> page, AssetEquipmentInfo query);
    AssetEquipmentInfo getEquipmentById(Long id);
    AssetEquipmentBundleDTO getEquipmentBundle(Long id);
    Long createEquipment(AssetEquipmentBundleDTO dto);
    boolean updateEquipment(AssetEquipmentBundleDTO dto);
    boolean deleteEquipments(List<Long> ids);

    List<AssetEquipmentInspectionBinding> listInspectionBindings(Long equipmentId);
    Long saveInspectionBinding(AssetEquipmentInspectionBinding binding);
    boolean deleteInspectionBindings(List<Long> ids);

    List<AssetEquipmentProductRelation> listProductRelations(Long equipmentId);
    Long saveProductRelation(AssetEquipmentProductRelation relation);
    boolean deleteProductRelations(List<Long> ids);
}
