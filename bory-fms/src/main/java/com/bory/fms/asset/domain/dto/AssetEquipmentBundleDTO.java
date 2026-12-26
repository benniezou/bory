package com.bory.fms.asset.domain.dto;

import com.bory.fms.asset.domain.AssetEquipmentInfo;
import com.bory.fms.asset.domain.AssetEquipmentInspectionBinding;
import com.bory.fms.asset.domain.AssetEquipmentProductRelation;
import java.io.Serializable;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public class AssetEquipmentBundleDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    @NotNull(message = "生产设备参数不能为空")
    private AssetEquipmentInfo equipment;
    private List<AssetEquipmentInspectionBinding> inspectionBindings;
    private List<AssetEquipmentProductRelation> productRelations;

    public AssetEquipmentInfo getEquipment() { return equipment; }
    public void setEquipment(AssetEquipmentInfo equipment) { this.equipment = equipment; }
    public List<AssetEquipmentInspectionBinding> getInspectionBindings() { return inspectionBindings; }
    public void setInspectionBindings(List<AssetEquipmentInspectionBinding> inspectionBindings) { this.inspectionBindings = inspectionBindings; }
    public List<AssetEquipmentProductRelation> getProductRelations() { return productRelations; }
    public void setProductRelations(List<AssetEquipmentProductRelation> productRelations) { this.productRelations = productRelations; }
}
