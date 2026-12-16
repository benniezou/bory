package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.PurchaseTaskItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

/** 采购任务明细 Mapper。 */
@Mapper
public interface PurchaseTaskItemMapper extends BaseMapper<PurchaseTaskItem> {

    /**
     * 有效分配量（02.1.4 §5.2 / T1）：
     * Σ未取消任务的分配数量 + Σ已取消任务的已执行数量（净额，红冲为负数已含）。
     * 行取消（line_status=CANCELLED）不计入分配侧；excludeTaskId 用于同任务改派时排除自身旧值。
     */
    @Select("SELECT IFNULL(SUM(x.v), 0) FROM ("
            + " SELECT ti.assigned_qty AS v"
            + "   FROM gad_purchase_task_item ti JOIN gad_purchase_task t ON t.id = ti.task_id"
            + "  WHERE ti.request_line_id = #{requestLineId} AND ti.company_id = #{companyId}"
            + "    AND ti.del_flag = '0' AND t.del_flag = '0'"
            + "    AND ti.line_status <> 'CANCELLED' AND t.status <> 'CANCELLED'"
            + "    AND ti.task_id <> IFNULL(#{excludeTaskId}, 0)"
            + "  UNION ALL"
            + " SELECT (SELECT IFNULL(SUM(ei.purchased_qty), 0)"
            + "             FROM gad_purchase_execution_item ei"
            + "             JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + "            WHERE ei.task_item_id = ti.id AND ei.del_flag = '0' AND e.del_flag = '0'"
            + "              AND e.status IN ('CONFIRMED', 'REVERSED')) AS v"
            + "   FROM gad_purchase_task_item ti JOIN gad_purchase_task t ON t.id = ti.task_id"
            + "  WHERE ti.request_line_id = #{requestLineId} AND ti.company_id = #{companyId}"
            + "    AND ti.del_flag = '0' AND t.del_flag = '0'"
            + "    AND ti.line_status <> 'CANCELLED' AND t.status = 'CANCELLED'"
            + "    AND ti.task_id <> IFNULL(#{excludeTaskId}, 0)"
            + ") x")
    BigDecimal sumEffectiveAssigned(@Param("companyId") Long companyId,
                                    @Param("requestLineId") Long requestLineId,
                                    @Param("excludeTaskId") Long excludeTaskId);

    /** 同一任务是否已挂载该请购明细（PT-E02，先查后插 + 唯一约束兜底）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_task_item"
            + " WHERE task_id = #{taskId} AND request_line_id = #{requestLineId} AND del_flag = '0'")
    long countAnchor(@Param("taskId") Long taskId, @Param("requestLineId") Long requestLineId);
}
