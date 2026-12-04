package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsOrderMaterial;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 委外用料清单表 Mapper，对应数据库表 os_order_material。
 * <p>仅使用 BaseMapper + 订单级物理删（草稿重存重建子行，避免历史行堆积）。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsOrderMaterialMapper extends BaseMapper<OsOrderMaterial>
{
    /**
     * 按订单ID物理删除用料行（绕过 @TableLogic）。
     */
    @Delete("DELETE FROM os_order_material WHERE order_id = #{orderId}")
    int deletePhysicallyByOrderId(@Param("orderId") Long orderId);
}
