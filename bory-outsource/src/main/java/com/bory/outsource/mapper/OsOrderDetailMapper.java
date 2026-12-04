package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsOrderDetail;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 委外订单明细表 Mapper，对应数据库表 os_order_detail。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsOrderDetailMapper extends BaseMapper<OsOrderDetail>
{
    /**
     * 按订单ID物理删除明细（绕过 @TableLogic，草稿重存时避免与 uk_os_detail_line 冲突）。
     */
    @Delete("DELETE FROM os_order_detail WHERE order_id = #{orderId}")
    int deletePhysicallyByOrderId(@Param("orderId") Long orderId);
}
