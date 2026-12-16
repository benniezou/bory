package com.bory.gad.asset.mapper;

import com.bory.gad.asset.domain.vo.AssetBusinessRecordView;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 资产时间轴与删除/报废守卫的业务记录只读投影。
 * <p>
 * 点检/维修业务已迁入 bory-eam，资产域不反向依赖 eam，仅以原生 SQL 读取共享旧表：
 * md_equipment_inspection（is_deleted 逻辑删除）、md_equipment_repair（无逻辑删除列）、
 * md_equipment（is_deleted 逻辑删除，只读计数，删除守卫用；2026-12-09 起取代 eam_equipment）。
 * 此处只做只读查询，表结构归属 eam 业务。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface AssetBusinessRecordViewMapper
{
    /** 资产的未删除点检记录（时间轴用） */
    @Select("SELECT inspection_no AS businessNo, inspection_result AS summary, inspection_date AS occurredAt "
            + "FROM md_equipment_inspection WHERE asset_id = #{assetId} AND is_deleted = 0")
    List<AssetBusinessRecordView> selectInspectionRecords(@Param("assetId") Long assetId);

    /** 资产的未删除点检记录数（删除守卫用） */
    @Select("SELECT COUNT(1) FROM md_equipment_inspection WHERE asset_id = #{assetId} AND is_deleted = 0")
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
    @Select("SELECT COUNT(1) FROM md_equipment_repair WHERE company_id = #{companyId} "
            + "AND asset_id = #{assetId} AND repair_status IN ('PENDING', 'REPAIRING')")
    long countOpenRepairs(@Param("companyId") Long companyId, @Param("assetId") Long assetId);

    /** 资产已引入的设备档案数（删除守卫用；md_equipment 逻辑删除 is_deleted） */
    @Select("SELECT COUNT(1) FROM md_equipment WHERE asset_id = #{assetId} AND is_deleted = 0")
    long countEamEquipments(@Param("assetId") Long assetId);
}
