package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsOrderOperation;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 委外工序明细表 Mapper，对应数据库表 os_order_operation。
 * <p>仅使用 BaseMapper + 订单级物理删（草稿重存重建子行，避免历史行堆积）。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsOrderOperationMapper extends BaseMapper<OsOrderOperation>
{
    /**
     * 按订单ID物理删除工序行（绕过 @TableLogic）。
     */
    @Delete("DELETE FROM os_order_operation WHERE order_id = #{orderId}")
    int deletePhysicallyByOrderId(@Param("orderId") Long orderId);
}
