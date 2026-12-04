package com.bory.outsource.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsCostRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 委外费用/对账明细表 Mapper，对应数据库表 os_cost_record。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsCostRecordMapper extends BaseMapper<OsCostRecord>
{
    /**
     * 汇总供应商在期间内未对账的金额。
     */
    @Select("SELECT COALESCE(SUM(amount),0) FROM os_cost_record WHERE supplier_id=#{supplierId} "
          + "AND reconcile_status='UNRECONCILED' AND biz_date BETWEEN #{start} AND #{end}")
    BigDecimal sumUnreconciled(@Param("supplierId") Long supplierId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    /**
     * 查询供应商在期间内未对账的费用行。
     */
    @Select("SELECT * FROM os_cost_record WHERE supplier_id=#{supplierId} "
          + "AND reconcile_status='UNRECONCILED' AND biz_date BETWEEN #{start} AND #{end} ORDER BY id")
    List<OsCostRecord> selectUnreconciled(@Param("supplierId") Long supplierId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    /**
     * 按对账单号锁定费用行（确认时锁定对账单与费用记录，防止并发篡改）。
     */
    @Select("SELECT * FROM os_cost_record WHERE reconcile_no=#{reconcileNo} ORDER BY id FOR UPDATE")
    List<OsCostRecord> selectByReconcileNoForUpdate(@Param("reconcileNo") String reconcileNo);
}
