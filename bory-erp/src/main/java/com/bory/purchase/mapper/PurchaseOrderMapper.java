package com.bory.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.purchase.domain.PurchaseOrder;
import org.apache.ibatis.annotations.Param;

/**
 * 采购订单主表 Mapper
 *
 * @author bory
 * @date 2026-11-29
 */
public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrder>
{
    /**
     * 加行锁读取订单头（当前读）：审批/关闭/编辑/删除/收货回写前先锁住，
     * 同一订单的状态迁移与累计数量回写全部串行化，与销售/生产模块纪律一致。
     */
    PurchaseOrder selectByIdForUpdate(@Param("id") Long id);
}
