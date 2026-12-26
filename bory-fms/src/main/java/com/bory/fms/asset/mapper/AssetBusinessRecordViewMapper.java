package com.bory.fms.asset.mapper;

import com.bory.fms.asset.domain.vo.AssetBusinessRecordView;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 资产时间轴与删除/报废守卫的业务记录只读投影。
 * <p>
 * 点检读侧已切统一引擎 insp_task（business_domain=EAM，object_id→md_equipment.id）；
 * 维修仍读 md_equipment_repair（旧表保留至维修链迁 EAM）；
 * md_equipment（is_deleted 逻辑删除，只读计数，删除守卫用；2026-12-09 起取代 eam_equipment）。
 * 此处只做只读查询，表结构归属设备业务侧。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface AssetBusinessRecordViewMapper
{
    /** 资产的点检任务（时间轴用；统一引擎 EAM 域） */
    @Select("SELECT t.task_code AS businessNo, t.task_status AS summary, "
            + "COALESCE(t.completed_at, t.started_at, t.scheduled_at) AS occurredAt "
            + "FROM insp_task t JOIN md_equipment e ON e.id = t.object_id AND e.is_deleted = 0 "
            + "WHERE t.business_domain = 'EAM' AND t.object_type = 'EQUIPMENT' "
            + "AND t.del_flag = '0' AND e.asset_id = #{assetId}")
    List<AssetBusinessRecordView> selectInspectionRecords(@Param("assetId") Long assetId);

    /** 资产的点检任务数（删除守卫用；取消任务不计） */
    @Select("SELECT COUNT(1) FROM insp_task t JOIN md_equipment e ON e.id = t.object_id AND e.is_deleted = 0 "
            + "WHERE t.business_domain = 'EAM' AND t.object_type = 'EQUIPMENT' "
            + "AND t.del_flag = '0' AND t.task_status <> 'CANCELLED' AND e.asset_id = #{assetId}")
    long countInspectionRecords(@Param("assetId") Long assetId);

    /** 资产的维修工单（时间轴用；发生时间口径 = 完结时间，未完结回退创建时间） */
    @Select("SELECT repair_no AS businessNo, fault_desc AS summary, "
            + "COALESCE(completed_time, create_time) AS occurredAt "
            + "FROM md_equipment_repair WHERE asset_id = #{assetId}")
    List<AssetBusinessRecordView> selectRepairRecords(@Param("assetId") Long assetId);

    /** 资产的维修工单数（删除守卫用） */
    @Select("SELECT COUNT(1) FROM md_equipment_repair WHERE asset_id = #{assetId}")
    long countRepairRecords(@Param("assetId") Long assetId);

    /** 资产未完结维修工单数（报废守卫用；状态口径与维修服务 PENDING/REPAIRING 一致） */
    @Select("SELECT COUNT(1) FROM md_equipment_repair "
            + "WHERE asset_id = #{assetId} AND repair_status IN ('PENDING', 'REPAIRING')")
    long countOpenRepairs(@Param("assetId") Long assetId);

    /** 资产已引入的设备档案数（删除守卫用；md_equipment 逻辑删除 is_deleted） */
    @Select("SELECT COUNT(1) FROM md_equipment WHERE asset_id = #{assetId} AND is_deleted = 0")
    long countEamEquipments(@Param("assetId") Long assetId);
}
