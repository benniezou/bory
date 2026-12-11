package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsReconcileStatement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 委外月度对账单主表 Mapper，对应数据库表 os_reconcile_statement。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsReconcileStatementMapper extends BaseMapper<OsReconcileStatement>
{
    /**
     * 按对账单ID锁定行，不存在返回 null。
     */
    OsReconcileStatement selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按供应商 + 期间查询对账单，不存在返回 null。
     */
    OsReconcileStatement selectBySupplierPeriod(@Param("supplierId") Long supplierId, @Param("period") String period);

    /**
     * 按供应商 + 期间锁定对账单行（费用写入前的关账校验），不存在返回 null。
     */
    OsReconcileStatement selectBySupplierPeriodForUpdate(@Param("supplierId") Long supplierId, @Param("period") String period);
}
