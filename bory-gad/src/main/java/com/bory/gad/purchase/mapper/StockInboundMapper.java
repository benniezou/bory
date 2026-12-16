package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.StockInbound;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 入库单 Mapper。
 *
 * <p>本接口同时承载库存过账所需的 {@code gad_stock_balance / gad_stock_transaction} 原语：
 * 入库确认必须在同一事务内完成「主表 CAS → 明细 → 余额增量 → 流水 → 留痕 → 幂等」
 * （02.5.3.2.5 D09 / IN-X07），拆到别的 Mapper 会让事务边界看起来像可分离，故集中在此。
 *
 * <p>余额维度唯一键是 {@code (company_id, item_id, location_id, lot_no)}，
 * 其中 location_id 可空：MySQL 唯一索引允许多行 NULL（02.1.7 §7.2 K1），
 * 因此本切片统一以 <b>0 号库位</b> 落库，不写 NULL；读取时用 {@code IFNULL(location_id,0)}
 * 兼容历史 NULL 行并直接按 id 增量更新，避免出现同维度双行。
 */
@Mapper
public interface StockInboundMapper extends BaseMapper<StockInbound> {

    /** 提交：业务态留 DRAFT，审核维度 NOT_REQUIRED/REJECTED → PENDING（矩阵 IN-T02）。 */
    @Update("UPDATE gad_stock_inbound SET review_status = 'PENDING', operator_id = #{operatorId},"
            + " version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'DRAFT' AND del_flag = '0'"
            + "   AND review_status IN ('NOT_REQUIRED', 'REJECTED')")
    int submit(@Param("companyId") Long companyId, @Param("id") Long id, @Param("operatorId") Long operatorId);

    /**
     * 确认过账：审核 APPROVED 与业务 CONFIRMED 同一语句落库（矩阵 R3 / IN-T03），
     * 谓词含 review_status = 'PENDING'，重复确认必然 0 行。
     */
    @Update("UPDATE gad_stock_inbound SET status = 'CONFIRMED', review_status = 'APPROVED',"
            + " reviewer_id = #{operatorId}, reviewed_at = NOW(3), confirmed_by = #{operatorId},"
            + " confirmed_at = NOW(3), version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'DRAFT' AND del_flag = '0'"
            + "   AND review_status = 'PENDING'")
    int confirm(@Param("companyId") Long companyId, @Param("id") Long id, @Param("operatorId") Long operatorId);

    /** 审核退回：只动审核维度，业务态保持 DRAFT（矩阵 IN-T04）。 */
    @Update("UPDATE gad_stock_inbound SET review_status = 'REJECTED', reviewer_id = #{operatorId},"
            + " reviewed_at = NOW(3), remark = CASE WHEN #{reason} IS NULL THEN remark ELSE #{reason} END,"
            + " version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'DRAFT' AND del_flag = '0'"
            + "   AND review_status = 'PENDING'")
    int reject(@Param("companyId") Long companyId, @Param("id") Long id,
               @Param("reason") String reason, @Param("operatorId") Long operatorId);

    /** 取消：仅未过账单据可整单取消（矩阵 IN-T08 / IN-X10，已生效不得通过取消恢复）。 */
    @Update("UPDATE gad_stock_inbound SET status = 'CANCELLED', version_no = version_no + 1"
            + " WHERE company_id = #{companyId} AND id = #{id} AND status = 'DRAFT' AND del_flag = '0'")
    int cancel(@Param("companyId") Long companyId, @Param("id") Long id);

    // ------------------------------------------------------ 库存余额（同事务）

    /** 取余额行并加锁；无行时（REPEATABLE READ 下）持唯一键间隙锁，阻断同维度并发插入。 */
    @Select("SELECT b.id AS balanceId, IFNULL(b.location_id, 0) AS locationId, b.on_hand_qty AS onHandQty,"
            + " b.reserved_qty AS reservedQty, b.frozen_qty AS frozenQty, b.available_qty AS availableQty,"
            + " IFNULL(b.inventory_amount, 0) AS inventoryAmount, b.average_unit_cost AS averageUnitCost,"
            + " b.unit_code AS unitCode"
            + " FROM gad_stock_balance b WHERE b.company_id = #{companyId} AND b.item_id = #{itemId}"
            + "   AND IFNULL(b.location_id, 0) = #{locationId} AND b.lot_no = #{lotNo} LIMIT 1 FOR UPDATE")
    Map<String, Object> selectBalanceForUpdate(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                                               @Param("locationId") Long locationId, @Param("lotNo") String lotNo);

    /**
     * 余额增量（只加不改语义字段）。
     *
     * <p>移动加权平均：{@code (原金额 + 本次金额) / (原数量 + 本次数量)}；
     * 本次无单价时保留原均价，不按 0 计入（02.1.7 §10 金额口径）。
     */
    @Update("UPDATE gad_stock_balance SET"
            + " average_unit_cost = CASE WHEN #{amount} IS NULL OR #{inQty} IS NULL OR #{inQty} <= 0 THEN average_unit_cost"
            + "   ELSE IFNULL((IFNULL(inventory_amount, 0) + #{amount}) / NULLIF(on_hand_qty + #{inQty}, 0),"
            + "        average_unit_cost) END,"
            + " on_hand_qty = on_hand_qty + #{inQty},"
            + " available_qty = available_qty + #{inQty},"
            + " inventory_amount = IFNULL(inventory_amount, 0) + IFNULL(#{amount}, 0),"
            + " unit_code = #{unitCode},"
            + " version_no = version_no + 1,"
            + " last_transaction_at = #{transactionAt}, updated_at = #{transactionAt}"
            + " WHERE company_id = #{companyId} AND id = #{balanceId}")
    int updateBalanceIncrement(@Param("companyId") Long companyId, @Param("balanceId") Long balanceId,
                               @Param("inQty") BigDecimal inQty, @Param("amount") BigDecimal amount,
                               @Param("unitCode") String unitCode,
                               @Param("transactionAt") java.time.LocalDateTime transactionAt);

    /** 新建余额行（available = on_hand − reserved − frozen，此处 reserved/frozen 恒为 0）。 */
    @Insert("INSERT INTO gad_stock_balance (id, company_id, item_id, location_id, lot_no, unit_code,"
            + " on_hand_qty, reserved_qty, frozen_qty, available_qty, average_unit_cost, inventory_amount,"
            + " version_no, last_transaction_at, updated_at)"
            + " VALUES (#{balanceId}, #{companyId}, #{itemId}, #{locationId}, #{lotNo}, #{unitCode},"
            + " #{inQty}, 0, 0, #{inQty}, #{unitCost}, #{amount}, 0, #{transactionAt}, #{transactionAt})")
    int insertBalance(@Param("balanceId") Long balanceId, @Param("companyId") Long companyId,
                      @Param("itemId") Long itemId, @Param("locationId") Long locationId,
                      @Param("lotNo") String lotNo, @Param("unitCode") String unitCode,
                      @Param("inQty") BigDecimal inQty, @Param("unitCost") BigDecimal unitCost,
                      @Param("amount") BigDecimal amount,
                      @Param("transactionAt") java.time.LocalDateTime transactionAt);

    /**
     * 库存流水：每条入库明细一行，{@code idempotency_key} 唯一（(company_id, idempotency_key)），
     * 是「同一明细重复过账」的最终防线（矩阵 IN-X08 / C-83）。
     */
    @Insert("INSERT INTO gad_stock_transaction (id, company_id, transaction_no, transaction_type,"
            + " business_type, business_id, business_line_id, item_id, location_id, lot_no, direction,"
            + " quantity, unit_code, unit_cost, amount, balance_before, balance_after, idempotency_key,"
            + " transaction_at, operator_id, created_at)"
            + " VALUES (#{id}, #{companyId}, #{transactionNo}, 'INBOUND', 'STOCK_INBOUND', #{inboundId},"
            + " #{inboundLineId}, #{itemId}, #{locationId}, #{lotNo}, 'IN', #{qty}, #{unitCode},"
            + " #{unitCost}, #{amount}, #{balanceBefore}, #{balanceAfter}, #{idempotencyKey},"
            + " #{transactionAt}, #{operatorId}, #{transactionAt})")
    int insertStockTransaction(@Param("id") Long id, @Param("companyId") Long companyId,
                               @Param("transactionNo") String transactionNo, @Param("inboundId") Long inboundId,
                               @Param("inboundLineId") Long inboundLineId, @Param("itemId") Long itemId,
                               @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                               @Param("qty") BigDecimal qty, @Param("unitCode") String unitCode,
                               @Param("unitCost") BigDecimal unitCost, @Param("amount") BigDecimal amount,
                               @Param("balanceBefore") BigDecimal balanceBefore,
                               @Param("balanceAfter") BigDecimal balanceAfter,
                               @Param("idempotencyKey") String idempotencyKey,
                               @Param("transactionAt") java.time.LocalDateTime transactionAt,
                               @Param("operatorId") Long operatorId);

    /** 原子性断言（IN-X07）：确认后流水行数必须等于明细行数。 */
    @Select("SELECT COUNT(1) FROM gad_stock_transaction WHERE company_id = #{companyId}"
            + " AND business_type = 'STOCK_INBOUND' AND business_id = #{inboundId}")
    long countTransactionsOfInbound(@Param("companyId") Long companyId, @Param("inboundId") Long inboundId);
}
