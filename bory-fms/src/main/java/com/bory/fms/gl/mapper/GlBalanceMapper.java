package com.bory.fms.gl.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.gl.domain.GlBalance;

public interface GlBalanceMapper extends BaseMapper<GlBalance>
{
    GlBalance selectForUpdate(@Param("periodId") Long periodId,
            @Param("subjectId") Long subjectId,
            @Param("currencyCode") String currencyCode);

    GlBalance selectPriorEnding(@Param("periodId") Long periodId,
            @Param("subjectId") Long subjectId,
            @Param("currencyCode") String currencyCode);

    List<GlBalance> selectViewByPeriod(@Param("periodId") Long periodId,
            @Param("subjectIds") List<Long> subjectIds,
            @Param("currencyCode") String currencyCode);

    /** 总账：会计年度内逐期间余额行（含期间序号，periodNo 升序） */
    List<GlBalance> selectViewByFiscalYear(@Param("fiscalYear") Integer fiscalYear,
            @Param("subjectIds") List<Long> subjectIds,
            @Param("currencyCode") String currencyCode);

    /** 明细账期初取数：期间+科目+币种唯一行，无行返回 null */
    GlBalance selectOneByKey(@Param("periodId") Long periodId,
            @Param("subjectId") Long subjectId,
            @Param("currencyCode") String currencyCode);

    int deleteByPeriod(@Param("periodId") Long periodId);
}
