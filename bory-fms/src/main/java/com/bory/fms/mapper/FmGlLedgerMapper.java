package com.bory.fms.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmGlLedger;

public interface FmGlLedgerMapper extends BaseMapper<FmGlLedger>
{
    IPage<FmGlLedger> selectLedgerPage(Page<FmGlLedger> page,
            @Param("periodId") Long periodId,
            @Param("subjectIds") List<Long> subjectIds,
            @Param("currencyCode") String currencyCode,
            @Param("voucherNo") String voucherNo,
            @Param("beginDate") LocalDate beginDate,
            @Param("endDate") LocalDate endDate);

    List<Map<String, Object>> aggregateBySubjectCurrency(@Param("periodId") Long periodId);

    /** 明细账：期间+科目全量分录（币种为空不过滤），按日期/凭证号/行号升序 */
    List<FmGlLedger> selectDetailBySubject(@Param("periodId") Long periodId,
            @Param("subjectId") Long subjectId,
            @Param("currencyCode") String currencyCode);

    /** 现金流量项目汇总：exactPeriodId 非空取单期，否则取期间号不超 maxPeriodNo 的年度累计 */
    List<Map<String, Object>> selectCashFlowTotals(@Param("fiscalYear") Integer fiscalYear,
            @Param("maxPeriodNo") Integer maxPeriodNo,
            @Param("exactPeriodId") Long exactPeriodId);

    /**
     * 报表取数：年度内已过账分录按科目汇总本位币借贷，排除期末结转凭证及其红字冲销。
     * <p>
     * exactPeriodId 非空取单期，否则取期间号不超 maxPeriodNo 的年度累计。
     */
    List<Map<String, Object>> sumPostedBySubject(@Param("fiscalYear") Integer fiscalYear,
            @Param("maxPeriodNo") Integer maxPeriodNo,
            @Param("exactPeriodId") Long exactPeriodId,
            @Param("excludeSourceType") String excludeSourceType);

    BigDecimal sumLocalDebit(@Param("periodId") Long periodId);

    BigDecimal sumLocalCredit(@Param("periodId") Long periodId);
}
