package com.bory.fms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.domain.FmGlBalance;

public interface FmGlBalanceMapper extends BaseMapper<FmGlBalance>
{
    FmGlBalance selectForUpdate(@Param("periodId") Long periodId,
            @Param("subjectId") Long subjectId,
            @Param("currencyCode") String currencyCode);

    FmGlBalance selectPriorEnding(@Param("periodId") Long periodId,
            @Param("subjectId") Long subjectId,
            @Param("currencyCode") String currencyCode);

    List<FmGlBalance> selectViewByPeriod(@Param("periodId") Long periodId,
            @Param("subjectIds") List<Long> subjectIds,
            @Param("currencyCode") String currencyCode);

    int deleteByPeriod(@Param("periodId") Long periodId);
}
