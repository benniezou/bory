package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.StockIssueLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface StockIssueLineMapper extends BaseMapper<StockIssueLine> {

    /**
     * 退库确认回写已退回数量（02.2.3 §4 可退余额 = 原签收数量 − 历史已退数量）。
     *
     * <p>SQL 层条件更新防退超：累加后不得超过 issued_qty；0 行由调用方翻译为可读错误。
     */
    @Update("UPDATE gad_stock_issue_line l JOIN gad_stock_issue i ON i.id = l.issue_id"
            + " SET l.returned_qty = l.returned_qty + #{qty},"
            + "     l.line_status = CASE WHEN l.returned_qty + #{qty} >= l.issued_qty"
            + "         THEN 'CLOSED' ELSE 'PARTIAL' END,"
            + "     l.updated_at = NOW(3)"
            + " WHERE l.id = #{lineId} AND i.company_id = #{companyId} AND i.status = 'ISSUED'"
            + "   AND l.line_status IN ('ISSUED', 'PARTIAL')"
            + "   AND l.returned_qty + #{qty} <= l.issued_qty")
    int increaseReturnedCapped(@Param("companyId") Long companyId, @Param("lineId") Long lineId,
                               @Param("qty") java.math.BigDecimal qty);

    /** 可退余额（口径 2：SUBMITTED 在途退库占用，DRAFT 不占用；excludeReturnId 传当前单，可为 null） */
    @Select("SELECT IFNULL(l.issued_qty, 0) - IFNULL(l.returned_qty, 0) - IFNULL(("
            + "  SELECT SUM(rl.returned_qty) FROM gad_stock_return_line rl"
            + "  JOIN gad_stock_return r ON r.id = rl.return_id"
            + "  WHERE rl.issue_line_id = l.id AND r.company_id = #{companyId}"
            + "    AND r.return_type = 'STOCK_RETURN' AND r.del_flag = '0'"
            + "    AND r.status = 'SUBMITTED'"
            + "    AND (#{excludeReturnId} IS NULL OR r.id <> #{excludeReturnId})"
            + " ), 0) AS returnable_qty"
            + " FROM gad_stock_issue_line l JOIN gad_stock_issue i ON i.id = l.issue_id"
            + " WHERE l.id = #{lineId} AND i.company_id = #{companyId} LIMIT 1")
    java.math.BigDecimal selectReturnableQty(@Param("companyId") Long companyId,
                                             @Param("lineId") Long lineId,
                                             @Param("excludeReturnId") Long excludeReturnId);
}
