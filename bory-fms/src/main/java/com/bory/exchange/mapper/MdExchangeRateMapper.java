package com.bory.exchange.mapper;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
import com.bory.exchange.domain.vo.ExchangeRateVO;
import org.apache.ibatis.annotations.Param;

/**
 * 历史汇率档案 Mapper。
 * <p>
 * 核心语句是 selectEffectiveRate：按业务日期取「当日或此前最近一个有效日期」的汇率，
 * 永不使用未来日期；其余为分页查询、历史曲线与 is_latest 维护。
 * </p>
 *
 * @author bory
 */
public interface MdExchangeRateMapper extends BaseMapper<MdExchangeRate>
{
    /**
     * 查询指定业务日期下有效的汇率（当日优先，缺失回退到此前最近生效日）。
     */
    MdExchangeRate selectEffectiveRate(@Param("currencyCode") String currencyCode,
                                       @Param("baseCurrencyCode") String baseCurrencyCode,
                                       @Param("rateType") String rateType,
                                       @Param("effectiveDate") LocalDate effectiveDate,
                                       @Param("providerCode") String providerCode);

    /** 汇率档案分页查询（联表币种档案补中文名/符号） */
    IPage<ExchangeRateVO> selectRatePage(IPage<ExchangeRateVO> page, @Param("q") ExchangeRateQuery query);

    /** 历史汇率（按币种+类型+日期区间，倒序） */
    List<ExchangeRateVO> selectHistory(@Param("currencyCode") String currencyCode,
                                       @Param("rateType") String rateType,
                                       @Param("providerCode") String providerCode,
                                       @Param("startDate") LocalDate startDate,
                                       @Param("endDate") LocalDate endDate);

    /** 某 (类型, 数据源) 下所有币种的最新记录 */
    List<ExchangeRateVO> selectLatestList(@Param("rateType") String rateType,
                                          @Param("providerCode") String providerCode);

    /** 将同 (币种, 本位币, 类型, 数据源) 的其他记录 is_latest 清零 */
    int clearLatestFlags(@Param("currencyCode") String currencyCode,
                         @Param("baseCurrencyCode") String baseCurrencyCode,
                         @Param("rateType") String rateType,
                         @Param("providerCode") String providerCode,
                         @Param("keepId") Long keepId);

    /** 将指定记录标记为最新 */
    int markLatest(@Param("id") Long id);

    /** 汇率档案表内最大生效日期（无记录返回 null） */
    LocalDate selectMaxEffectiveDate();
}
