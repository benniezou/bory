package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsOrderChange;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 委外订单变更记录表 Mapper，对应数据库表 os_order_change。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsOrderChangeMapper extends BaseMapper<OsOrderChange>
{
    /**
     * 按变更单ID锁定行，不存在返回 null。
     */
    @Select("SELECT * FROM os_order_change WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    OsOrderChange selectByIdForUpdate(@Param("id") Long id);
}
