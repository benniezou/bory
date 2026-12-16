package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.purchase.domain.StockBalance;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 库存余额 Mapper。
 *
 * <p>加减必须走本接口的条件更新（SQL 层防负可用量），禁止「先查再改」；
 * 0 行由调用方用 {@code OptimisticLockUtils.checkUpdated} 翻译成可读冲突/余额不足错误。
 */
@Mapper
public interface StockBalanceMapper extends BaseMapper<StockBalance> {

    /** 维度定位（uk company/item/location/lot）；location_id 可空，用 null 安全等值。 */
    @Select("SELECT * FROM gad_stock_balance WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + " AND location_id <=> #{locationId} AND lot_no <=> #{lotNo} LIMIT 1")
    StockBalance selectByDimension(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                                   @Param("locationId") Long locationId, @Param("lotNo") String lotNo);

    /**
     * 领用签收扣减：现存与可用同减；available/on_hand 任一不足则 0 行（不允许负库存）。
     */
    @Update("UPDATE gad_stock_balance SET on_hand_qty = on_hand_qty - #{qty},"
            + "    available_qty = available_qty - #{qty},"
            + "    version_no = version_no + 1, last_transaction_at = #{txnAt}, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}"
            + "   AND available_qty >= #{qty} AND on_hand_qty >= #{qty}")
    int deductForIssue(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                       @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                       @Param("qty") BigDecimal qty, @Param("txnAt") java.time.LocalDateTime txnAt);

    /**
     * 退库合格回补：现存与可用同增（USABLE → AVAILABLE，02.2.3 §4.3）。
     */
    @Update("UPDATE gad_stock_balance SET on_hand_qty = on_hand_qty + #{qty},"
            + "    available_qty = available_qty + #{qty},"
            + "    version_no = version_no + 1, last_transaction_at = #{txnAt}, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}")
    int addAvailableForReturn(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                              @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                              @Param("qty") BigDecimal qty, @Param("txnAt") java.time.LocalDateTime txnAt);

    /**
     * 退库待检隔离回补：现存与冻结同增、可用不变
     * （INSPECTION_HOLD 落 frozen 内占用，与 02.2.6 SCRAP_HOLD 同构，不新增库存状态）。
     */
    @Update("UPDATE gad_stock_balance SET on_hand_qty = on_hand_qty + #{qty},"
            + "    frozen_qty = frozen_qty + #{qty},"
            + "    version_no = version_no + 1, last_transaction_at = #{txnAt}, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}")
    int addIsolatedForReturn(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                             @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                             @Param("qty") BigDecimal qty, @Param("txnAt") java.time.LocalDateTime txnAt);

    /**
     * 调拨调入/盘点盘盈/冲销回补/报废释放：现存与可用同增。
     */
    @Update("UPDATE gad_stock_balance SET on_hand_qty = on_hand_qty + #{qty},"
            + "    available_qty = available_qty + #{qty},"
            + "    version_no = version_no + 1, last_transaction_at = #{txnAt}, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}")
    int increaseOnHandAndAvailable(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                                   @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                                   @Param("qty") BigDecimal qty,
                                   @Param("txnAt") java.time.LocalDateTime txnAt);

    /**
     * 调拨调出/盘点盘亏/冲销扣回：现存与可用同减；available/on_hand 任一不足则 0 行。
     */
    @Update("UPDATE gad_stock_balance SET on_hand_qty = on_hand_qty - #{qty},"
            + "    available_qty = available_qty - #{qty},"
            + "    version_no = version_no + 1, last_transaction_at = #{txnAt}, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}"
            + "   AND available_qty >= #{qty} AND on_hand_qty >= #{qty}")
    int decreaseOnHandAndAvailable(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                                   @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                                   @Param("qty") BigDecimal qty,
                                   @Param("txnAt") java.time.LocalDateTime txnAt);

    /**
     * 冻结占用（02.2.6）：frozen 增、available 减，on_hand 不变；可用不足则 0 行。
     */
    @Update("UPDATE gad_stock_balance SET frozen_qty = frozen_qty + #{qty},"
            + "    available_qty = available_qty - #{qty},"
            + "    version_no = version_no + 1, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}"
            + "   AND available_qty >= #{qty}")
    int holdForFreeze(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                      @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                      @Param("qty") BigDecimal qty);

    /**
     * 解冻/取消冻结/报废申请撤销：frozen 减、available 增，on_hand 不变；冻结不足则 0 行。
     */
    @Update("UPDATE gad_stock_balance SET frozen_qty = frozen_qty - #{qty},"
            + "    available_qty = available_qty + #{qty},"
            + "    version_no = version_no + 1, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}"
            + "   AND frozen_qty >= #{qty}")
    int releaseFreeze(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                      @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                      @Param("qty") BigDecimal qty);

    /**
     * 报废处置（02.2.6）：on_hand 与 frozen 同减（审批时已转入 SCRAP_HOLD），可用不变；任一不足则 0 行。
     */
    @Update("UPDATE gad_stock_balance SET on_hand_qty = on_hand_qty - #{qty},"
            + "    frozen_qty = frozen_qty - #{qty},"
            + "    version_no = version_no + 1, last_transaction_at = #{txnAt}, updated_at = NOW(3)"
            + " WHERE company_id = #{companyId} AND item_id = #{itemId}"
            + "   AND location_id <=> #{locationId} AND lot_no <=> #{lotNo}"
            + "   AND frozen_qty >= #{qty} AND on_hand_qty >= #{qty}")
    int deductForScrap(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                       @Param("locationId") Long locationId, @Param("lotNo") String lotNo,
                       @Param("qty") BigDecimal qty, @Param("txnAt") java.time.LocalDateTime txnAt);

    /**
     * 按物品聚合的余额分页（02.2.8：同一物品跨仓位/批次汇总四量）。
     *
     * <p>orderBy 必须由服务层白名单生成（仅可用/现存/更新时间三列的方向枚举），严禁拼接用户输入。
     */
    @Select("<script>"
            + "SELECT item_id, MAX(unit_code) AS unit_code, SUM(on_hand_qty) AS on_hand_qty,"
            + " SUM(reserved_qty) AS reserved_qty, SUM(frozen_qty) AS frozen_qty,"
            + " SUM(available_qty) AS available_qty, SUM(inventory_amount) AS inventory_amount,"
            + " MAX(updated_at) AS updated_at"
            + " FROM gad_stock_balance WHERE company_id = #{companyId}"
            + "<if test='itemId != null'> AND item_id = #{itemId}</if>"
            + "<if test='itemIds != null and itemIds.size() > 0'>"
            + " AND item_id IN <foreach collection='itemIds' item='it' open='(' separator=',' close=')'>#{it}</foreach>"
            + "</if>"
            + " GROUP BY item_id ORDER BY ${orderBy}"
            + "</script>")
    IPage<StockBalance> selectAggPageByItem(Page<StockBalance> page, @Param("companyId") Long companyId,
                                            @Param("itemId") Long itemId, @Param("itemIds") java.util.List<Long> itemIds,
                                            @Param("orderBy") String orderBy);
}
