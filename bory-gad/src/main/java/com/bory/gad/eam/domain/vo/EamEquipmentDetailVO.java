package com.bory.gad.eam.domain.vo;

import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.eam.domain.AssetRepairRecord;
import com.bory.gad.eam.domain.EamCalibrationRecord;
import com.bory.gad.eam.domain.EamEquipment;
import com.bory.gad.eam.domain.EamMaintenanceTask;
import java.util.List;

/**
 * 设备档案详情（设备快照 + 来源资产 + 最近业务记录）。
 *
 * @author bory
 */
public class EamEquipmentDetailVO
{
    /** 设备档案 */
    private EamEquipment equipment;

    /** 来源资产（只读） */
    private AssetInfo asset;

    /** 最近维修记录（按来源资产关联，最多 5 条） */
    private List<AssetRepairRecord> recentRepairs;

    /** 最近保养任务（按设备关联，最多 5 条） */
    private List<EamMaintenanceTask> recentMaintenances;

    /** 最近校准记录（按设备关联，最多 5 条） */
    private List<EamCalibrationRecord> recentCalibrations;

    public EamEquipment getEquipment() { return equipment; }
    public void setEquipment(EamEquipment equipment) { this.equipment = equipment; }

    public AssetInfo getAsset() { return asset; }
    public void setAsset(AssetInfo asset) { this.asset = asset; }

    public List<AssetRepairRecord> getRecentRepairs() { return recentRepairs; }
    public void setRecentRepairs(List<AssetRepairRecord> recentRepairs) { this.recentRepairs = recentRepairs; }

    public List<EamMaintenanceTask> getRecentMaintenances() { return recentMaintenances; }
    public void setRecentMaintenances(List<EamMaintenanceTask> recentMaintenances) { this.recentMaintenances = recentMaintenances; }

    public List<EamCalibrationRecord> getRecentCalibrations() { return recentCalibrations; }
    public void setRecentCalibrations(List<EamCalibrationRecord> recentCalibrations) { this.recentCalibrations = recentCalibrations; }
}
