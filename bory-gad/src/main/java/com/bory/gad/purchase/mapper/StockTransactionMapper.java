package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.StockTransaction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

@Mapper
public interface StockTransactionMapper extends BaseMapper<StockTransaction> {

    /** 过账前取变动前余额，用于流水 balance_before/balance_after 断言（02.2.8 §6.2.1 顺序口径）。 */
    @Select("SELECT on_hand_qty FROM gad_stock_balance WHERE company_id = #{companyId}"
            + " AND item_id = #{itemId} AND location_id <=> #{locationId} AND lot_no <=> #{lotNo} LIMIT 1")
    BigDecimal selectOnHandBefore(@Param("companyId") Long companyId, @Param("itemId") Long itemId,
                                  @Param("locationId") Long locationId, @Param("lotNo") String lotNo);

    /** 同一动作是否已过账（重复点击兜底，uk company_id + idempotency_key 之前的显式检查）。 */
    @Select("SELECT COUNT(1) FROM gad_stock_transaction WHERE company_id = #{companyId}"
            + " AND idempotency_key = #{key}")
    long countByIdempotencyKey(@Param("companyId") Long companyId, @Param("key") String key);
}
