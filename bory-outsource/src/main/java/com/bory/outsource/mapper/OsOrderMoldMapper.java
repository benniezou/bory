package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsOrderMold;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 委外订单模具关联表 Mapper，对应数据库表 os_order_mold。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsOrderMoldMapper extends BaseMapper<OsOrderMold>
{
    /**
     * 按订单模具ID锁定行，不存在返回 null。
     */
    @Select("SELECT * FROM os_order_mold WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    OsOrderMold selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按订单ID物理删除模具关联行（绕过 @TableLogic，草稿重存时重建）。
     */
    @Delete("DELETE FROM os_order_mold WHERE order_id = #{orderId}")
    int deletePhysicallyByOrderId(@Param("orderId") Long orderId);
}
