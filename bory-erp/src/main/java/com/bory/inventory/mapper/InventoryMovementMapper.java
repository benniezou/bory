package com.bory.inventory.mapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 存货收发存报表取数（只读 inv_transaction）
 * <p>
 * 期初与窗口内收发分两条聚合查询，在服务层按物料合并；收入/发出剔除
 * 库内状态转换 doc_type=QC_INSP_LOT（成对出现、物料层净额恒零）。
 *
 * @author bory
 * @date 2026-12-11
 */
@Mapper
public interface InventoryMovementMapper
{
    /** 起始时间之前的流水净额（IN 加、OUT 减），按物料汇总 */
    List<Map<String, Object>> selectOpeningByMaterial(@Param("beginTime") LocalDateTime beginTime,
            @Param("warehouseSiteId") Long warehouseSiteId,
            @Param("materialCode") String materialCode);

    /** 窗口 [beginTime, endTime) 内的收入/发出合计（剔除 QC_INSP_LOT），按物料汇总 */
    List<Map<String, Object>> selectPeriodMovement(@Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("warehouseSiteId") Long warehouseSiteId,
            @Param("materialCode") String materialCode);
}
