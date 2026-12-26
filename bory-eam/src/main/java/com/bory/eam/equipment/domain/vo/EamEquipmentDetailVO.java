package com.bory.eam.equipment.domain.vo;

import com.bory.common.port.AssetArchivePort;
import com.bory.eam.repair.domain.AssetRepairRecord;
import com.bory.eam.calibration.domain.EamCalibrationRecord;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.maintenance.domain.EamMaintTask;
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
    private AssetArchivePort.AssetSnapshot asset;

    /** 最近维修记录（按来源资产关联，最多 5 条） */
    private List<AssetRepairRecord> recentRepairs;

    /** 最近保养任务（按设备关联，最多 5 条） */
    private List<EamMaintTask> recentMaintenances;

    /** 最近校准记录（按设备关联，最多 5 条） */
    private List<EamCalibrationRecord> recentCalibrations;

    public EamEquipment getEquipment() { return equipment; }
    public void setEquipment(EamEquipment equipment) { this.equipment = equipment; }

    public AssetArchivePort.AssetSnapshot getAsset() { return asset; }
    public void setAsset(AssetArchivePort.AssetSnapshot asset) { this.asset = asset; }

    public List<AssetRepairRecord> getRecentRepairs() { return recentRepairs; }
    public void setRecentRepairs(List<AssetRepairRecord> recentRepairs) { this.recentRepairs = recentRepairs; }

    public List<EamMaintTask> getRecentMaintenances() { return recentMaintenances; }
    public void setRecentMaintenances(List<EamMaintTask> recentMaintenances) { this.recentMaintenances = recentMaintenances; }

    public List<EamCalibrationRecord> getRecentCalibrations() { return recentCalibrations; }
    public void setRecentCalibrations(List<EamCalibrationRecord> recentCalibrations) { this.recentCalibrations = recentCalibrations; }
}
