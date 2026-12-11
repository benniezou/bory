package com.bory.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.purchase.domain.PurchaseRequisition;
import org.apache.ibatis.annotations.Param;

/**
 * 采购申请主表 Mapper
 *
 * @author bory
 * @date 2026-11-29
 */
public interface PurchaseRequisitionMapper extends BaseMapper<PurchaseRequisition>
{
    /**
     * 加行锁读取申请头（当前读）：编辑/删除/审批/转单前先锁住，
     * 同一申请的状态迁移与剩余量消化全部串行化，与订单/收货模块纪律一致。
     */
    PurchaseRequisition selectByIdForUpdate(@Param("id") Long id);
}
