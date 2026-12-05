package com.bory.eam.domain.vo;

import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.EamEquipment;

/**
 * 设备档案详情（设备快照 + 来源资产）。
 * <p>
 * 最近维修/保养/校准记录在 T8/T10/T12 完成后追加对应列表字段。
 * </p>
 *
 * @author bory
 */
public class EamEquipmentDetailVO
{
    /** 设备档案 */
    private EamEquipment equipment;

    /** 来源资产（只读） */
    private AssetInfo asset;

    public EamEquipment getEquipment() { return equipment; }
    public void setEquipment(EamEquipment equipment) { this.equipment = equipment; }

    public AssetInfo getAsset() { return asset; }
    public void setAsset(AssetInfo asset) { this.asset = asset; }
}
