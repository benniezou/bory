package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.ReconciliationDiff;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 对账差异（表 gad_reconciliation_diff）。
 *
 * <p>差异按期滚动：未关闭的进入下期（current_period_key 前移、carry_periods+1），
 * 连续超过 3 期未结要升级；只有 CLOSED 才从清单消失，且必须填关闭原因（AC8-E08）。
 */
@Mapper
public interface ReconciliationDiffMapper extends BaseMapper<ReconciliationDiff> {

    /** 同源同类型的未关闭差异（重复登记时提示已有差异号，不再开第二条）。 */
    @Select("SELECT * FROM gad_reconciliation_diff WHERE company_id = #{companyId} AND diff_type = #{diffType}"
            + " AND del_flag = '0' AND status <> 'CLOSED'"
            + " AND source_business_type = #{sourceType} AND (#{sourceId,jdbcType=BIGINT} IS NULL"
            + "   OR source_business_id = #{sourceId,jdbcType=BIGINT})"
            + " ORDER BY id DESC LIMIT 1")
    ReconciliationDiff selectOpenSameSource(@Param("companyId") Long companyId,
                                            @Param("diffType") String diffType,
                                            @Param("sourceType") String sourceType,
                                            @Param("sourceId") Long sourceId);

    /** 结转清单：截止上期仍未关闭的差异（月结滚动入口）。 */
    @Select("SELECT * FROM gad_reconciliation_diff WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND status IN ('OPEN','CARRY_FORWARD','PROCESSING','ESCALATED')"
            + " AND current_period_key < #{periodKey} ORDER BY current_period_key, id")
    List<ReconciliationDiff> selectOpenBefore(@Param("companyId") Long companyId,
                                             @Param("periodKey") String periodKey);

    /** 本期未关闭差异数（AC8-E07 阻断阈值判定，按币种分别给）。 */
    @Select("SELECT currency_code AS currencyCode, COUNT(1) AS openCount,"
            + " IFNULL(SUM(diff_amount), 0) AS diffAmount"
            + " FROM gad_reconciliation_diff WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND status <> 'CLOSED' AND current_period_key <= #{periodKey}"
            + " GROUP BY currency_code ORDER BY currency_code")
    List<Map<String, Object>> sumOpenByPeriod(@Param("companyId") Long companyId,
                                              @Param("periodKey") String periodKey);

    /** 长期未关闭（滚动超阈值）清单，PR-10 高亮。 */
    @Select("SELECT * FROM gad_reconciliation_diff WHERE company_id = #{companyId} AND del_flag = '0'"
            + " AND status <> 'CLOSED' AND carry_periods >= #{threshold}"
            + " ORDER BY carry_periods DESC, id DESC LIMIT 200")
    List<ReconciliationDiff> selectLongOpen(@Param("companyId") Long companyId,
                                            @Param("threshold") int threshold);

    /** 差异金额合计（月结 diff_amount 列）：无差异返回 0，无期间数据不虚构。 */
    @Select("SELECT IFNULL(SUM(diff_amount), 0) FROM gad_reconciliation_diff"
            + " WHERE company_id = #{companyId} AND del_flag = '0' AND status <> 'CLOSED'"
            + " AND current_period_key <= #{periodKey} AND currency_code = #{currencyCode}")
    BigDecimal sumOpenAmount(@Param("companyId") Long companyId, @Param("periodKey") String periodKey,
                             @Param("currencyCode") String currencyCode);
}
