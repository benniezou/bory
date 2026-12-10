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

    BigDecimal sumLocalDebit(@Param("periodId") Long periodId);

    BigDecimal sumLocalCredit(@Param("periodId") Long periodId);
}
