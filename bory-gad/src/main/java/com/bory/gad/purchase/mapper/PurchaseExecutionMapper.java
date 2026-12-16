package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.PurchaseExecution;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 采购执行记录 Mapper。
 *
 * <p>净额口径（brief §4）：已确认执行净额 = Σ status IN ('CONFIRMED','REVERSED')，
 * 红冲单（REVERSED）以负数参与，不再重复减退库。直采拆分检测按 02.1.5 §4.4 三式落 SQL。
 */
@Mapper
public interface PurchaseExecutionMapper extends BaseMapper<PurchaseExecution> {

    /** 供应商名称快照（跨模块只读；supplier 表软删列是 is_deleted）。 */
    @Select("SELECT s.supplier_name FROM supplier s WHERE s.id = #{supplierId} AND s.is_deleted = 0 LIMIT 1")
    String selectSupplierName(@Param("supplierId") Long supplierId);

    /** 任务下指定状态的执行单数量（SUBMITTED 存在与否决定确认轨回退）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_execution"
            + " WHERE company_id = #{companyId} AND task_id = #{taskId} AND del_flag = '0'"
            + " AND status = #{status}")
    long countByTaskAndStatus(@Param("companyId") Long companyId, @Param("taskId") Long taskId,
                              @Param("status") String status);

    /** 任务下各任务行净执行量（CONFIRMED + REVERSED 负数），任务完成度重算用。 */
    @Select("SELECT ei.task_item_id AS taskItemId, IFNULL(SUM(ei.purchased_qty), 0) AS netQty,"
            + " IFNULL(SUM(ei.amount), 0) AS netAmount"
            + " FROM gad_purchase_execution_item ei JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + " WHERE e.company_id = #{companyId} AND e.task_id = #{taskId} AND e.del_flag = '0'"
            + "   AND ei.del_flag = '0' AND e.status IN ('CONFIRMED', 'REVERSED')"
            + "   AND ei.task_item_id IS NOT NULL"
            + " GROUP BY ei.task_item_id")
    List<Map<String, Object>> selectNetExecutedByTask(@Param("companyId") Long companyId,
                                                      @Param("taskId") Long taskId);

    /** 单任务行的净执行量（变更守卫：purchased &gt; 0 不得改数量/单价，PT-E07）。 */
    @Select("SELECT IFNULL(SUM(ei.purchased_qty), 0)"
            + " FROM gad_purchase_execution_item ei JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + " WHERE e.company_id = #{companyId} AND ei.task_item_id = #{taskItemId} AND e.del_flag = '0'"
            + "   AND ei.del_flag = '0' AND e.status IN ('CONFIRMED', 'REVERSED')")
    BigDecimal sumNetQtyByTaskItem(@Param("companyId") Long companyId,
                                   @Param("taskItemId") Long taskItemId);

    /** 任务行已占用量 = 净确认 + 在途（SUBMITTED），提交时校验 Σ ≤ assigned（PUR-X02）。 */
    @Select("SELECT IFNULL(SUM(ei.purchased_qty), 0)"
            + " FROM gad_purchase_execution_item ei JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + " WHERE e.company_id = #{companyId} AND ei.task_item_id = #{taskItemId} AND e.del_flag = '0'"
            + "   AND ei.del_flag = '0' AND e.status IN ('CONFIRMED', 'REVERSED', 'SUBMITTED')"
            + "   AND e.id <> IFNULL(#{excludeExecutionId}, 0)")
    BigDecimal sumOccupiedQtyByTaskItem(@Param("companyId") Long companyId,
                                        @Param("taskItemId") Long taskItemId,
                                        @Param("excludeExecutionId") Long excludeExecutionId);

    /** 已被红冲的原单净额（≤0 说明已全额冲销，不允许再冲，X08）。 */
    @Select("SELECT IFNULL(SUM(ei.amount), 0)"
            + " FROM gad_purchase_execution_item ei JOIN gad_purchase_execution e ON e.id = ei.execution_id"
            + " WHERE e.company_id = #{companyId} AND ei.execution_id = #{executionId} AND e.del_flag = '0'"
            + "   AND ei.del_flag = '0' AND e.status IN ('CONFIRMED', 'REVERSED')"
            + "   AND (e.id = #{executionId} OR e.reversal_of_id = #{executionId})")
    BigDecimal sumNetAmountCoveringReversals(@Param("companyId") Long companyId,
                                             @Param("executionId") Long executionId);

    /** 同一执行单是否已存在未作废红冲单。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_execution"
            + " WHERE company_id = #{companyId} AND reversal_of_id = #{executionId} AND del_flag = '0'"
            + "   AND status <> 'CANCELLED'")
    long countActiveReversals(@Param("companyId") Long companyId, @Param("executionId") Long executionId);

    // ------------------------------------------------ 拆分规避检测三式（02.1.5 §4.4）

    /** 式一：同任务同日直采笔数（不含本单；DRAFT 在途也计入，防并行拆单）。 */
    @Select("SELECT COUNT(1) FROM gad_purchase_execution"
            + " WHERE company_id = #{companyId} AND task_id = #{taskId} AND execution_type = 'DIRECT'"
            + "   AND purchase_date = #{purchaseDate} AND del_flag = '0' AND status <> 'CANCELLED'"
            + "   AND id <> IFNULL(#{excludeExecutionId}, 0)")
    long countDirectSameTaskSameDay(@Param("companyId") Long companyId, @Param("taskId") Long taskId,
                                    @Param("purchaseDate") LocalDate purchaseDate,
                                    @Param("excludeExecutionId") Long excludeExecutionId);

    /** 式一金额侧：同任务同日直采累计金额（CONFIRMED+REVERSED+SUBMITTED，不含本单）。 */
    @Select("SELECT IFNULL(SUM(amount), 0) FROM gad_purchase_execution"
            + " WHERE company_id = #{companyId} AND task_id = #{taskId} AND execution_type = 'DIRECT'"
            + "   AND purchase_date = #{purchaseDate} AND del_flag = '0'"
            + "   AND status IN ('SUBMITTED', 'CONFIRMED', 'REVERSED')"
            + "   AND id <> IFNULL(#{excludeExecutionId}, 0)")
    BigDecimal sumDirectSameTaskSameDay(@Param("companyId") Long companyId, @Param("taskId") Long taskId,
                                        @Param("purchaseDate") LocalDate purchaseDate,
                                        @Param("excludeExecutionId") Long excludeExecutionId);

    /** 式二：同供应商 + 同分类近 30 日直采累计（红冲负数参与）。 */
    @Select("SELECT IFNULL(SUM(ei.amount), 0)"
            + " FROM gad_purchase_execution e"
            + " JOIN gad_purchase_execution_item ei ON ei.execution_id = e.id"
            + " JOIN gad_purchase_request_line l ON l.id = ei.request_line_id"
            + " WHERE e.company_id = #{companyId} AND e.supplier_id = #{supplierId}"
            + "   AND e.execution_type = 'DIRECT' AND e.del_flag = '0' AND ei.del_flag = '0'"
            + "   AND e.status IN ('CONFIRMED', 'REVERSED')"
            + "   AND e.purchase_date >= DATE_SUB(CURDATE(), INTERVAL 30 DAY)"
            + "   AND (#{categoryId} IS NULL OR l.category_id = #{categoryId})"
            + "   AND e.id <> IFNULL(#{excludeExecutionId}, 0)")
    BigDecimal sumDirectSupplierCategory30d(@Param("companyId") Long companyId,
                                            @Param("supplierId") Long supplierId,
                                            @Param("categoryId") Long categoryId,
                                            @Param("excludeExecutionId") Long excludeExecutionId);

    /** 式三：同经办人自然月直采累计（口径=已确认+红冲负数，跨月自动归零）。 */
    @Select("SELECT IFNULL(SUM(amount), 0) FROM gad_purchase_execution"
            + " WHERE company_id = #{companyId} AND executor_id = #{executorId}"
            + "   AND execution_type = 'DIRECT' AND del_flag = '0'"
            + "   AND status IN ('CONFIRMED', 'REVERSED')"
            + "   AND purchase_date >= #{monthStart} AND purchase_date <= #{monthEnd}"
            + "   AND id <> IFNULL(#{excludeExecutionId}, 0)")
    BigDecimal sumDirectMonthlyByExecutor(@Param("companyId") Long companyId,
                                          @Param("executorId") Long executorId,
                                          @Param("monthStart") LocalDate monthStart,
                                          @Param("monthEnd") LocalDate monthEnd,
                                          @Param("excludeExecutionId") Long excludeExecutionId);
}
