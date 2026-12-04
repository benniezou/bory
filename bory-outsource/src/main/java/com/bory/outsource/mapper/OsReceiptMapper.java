package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsReceipt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 委外收货单主表 Mapper，对应数据库表 os_receipt。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsReceiptMapper extends BaseMapper<OsReceipt>
{
    /**
     * 按收货单ID锁定行，不存在返回 null。
     */
    @Select("SELECT * FROM os_receipt WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    OsReceipt selectByIdForUpdate(@Param("id") Long id);
}
