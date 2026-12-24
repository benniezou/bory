package com.bory.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.inventory.domain.InventoryTransaction;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存变动流水 Mapper（只追加；幂等键 uk_inv_tx_idem 在库层兜底防重）
 *
 * @author bory
 * @date 2026-11-30
 */
@Mapper
public interface InventoryTransactionMapper extends BaseMapper<InventoryTransaction>
{
}
