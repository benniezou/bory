package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.ArrivalItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/** 到货登记明细 Mapper。 */
@Mapper
public interface ArrivalItemMapper extends BaseMapper<ArrivalItem> {

    /**
     * 验收确认回写已验收量（累加，不覆盖）。
     *
     * <p>WHERE 必带 company_id + del_flag，并把「累计验收不得超过累计到货」（02.1.6 N3 / 矩阵 ACC-X04）
     * 写成 SQL 谓词：并发下由本条语句兜底，返回 0 行即数量越界或明细已删。
     */
    @Update("UPDATE gad_arrival_item SET accepted_qty = accepted_qty + #{qualified},"
            + " unaccepted_qty = unaccepted_qty + #{unqualified}"
            + " WHERE company_id = #{companyId} AND id = #{id} AND del_flag = '0'"
            + " AND arrived_qty >= accepted_qty + unaccepted_qty + #{qualified} + #{unqualified}")
    int accumulateAccepted(@Param("companyId") Long companyId, @Param("id") Long id,
                           @Param("qualified") BigDecimal qualified,
                           @Param("unqualified") BigDecimal unqualified);

    /** 整单删除明细（草稿编辑整组替换；明细无 version，随主表乐观锁一并提交）。 */
    @Update("UPDATE gad_arrival_item SET del_flag = '2' WHERE company_id = #{companyId}"
            + " AND arrival_id = #{arrivalId} AND del_flag = '0'")
    int softDeleteByArrival(@Param("companyId") Long companyId, @Param("arrivalId") Long arrivalId);

    /** 该到货单剩余未验数量合计（= 0 时登记单可判定为验收完结）。 */
    @Select("SELECT IFNULL(SUM(arrived_qty - accepted_qty - unaccepted_qty), 0) FROM gad_arrival_item"
            + " WHERE company_id = #{companyId} AND arrival_id = #{arrivalId} AND del_flag = '0'")
    BigDecimal sumUninspectedQty(@Param("companyId") Long companyId, @Param("arrivalId") Long arrivalId);
}
