package com.bory.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.purchase.domain.PurchaseOrderChange;
import org.apache.ibatis.annotations.Param;

/**
 * 采购订单变更单 Mapper
 * <p>
 * 变更单只追加审批状态，不物理删除；审批/驳回前按变更单ID加行锁当前读，
 * 与采购订单头行锁一起把同一单据的变更审批串行化。
 * </p>
 *
 * @author bory
 * @date 2026-12-15
 */
public interface PurchaseOrderChangeMapper extends BaseMapper<PurchaseOrderChange>
{
    /**
     * 加行锁读取变更单（当前读）：审批/驳回前先锁住，避免并发重复审批重复回写订单
     */
    PurchaseOrderChange selectByIdForUpdate(@Param("id") Long id);
}
