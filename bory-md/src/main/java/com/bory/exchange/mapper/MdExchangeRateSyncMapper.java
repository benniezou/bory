package com.bory.exchange.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.exchange.domain.MdExchangeRateSync;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
import org.apache.ibatis.annotations.Param;

/**
 * 汇率同步批次 Mapper。
 *
 * @author bory
 */
public interface MdExchangeRateSyncMapper extends BaseMapper<MdExchangeRateSync>
{
    /** 最近一个批次（不限状态） */
    MdExchangeRateSync selectLatestBatch();

    /** 当前运行中的批次（用于互斥与状态展示），无则 null */
    MdExchangeRateSync selectRunningBatch();

    /** 指定数据源最近一次成功/部分成功的批次 */
    MdExchangeRateSync selectLastFinishedBatch(@Param("providerCode") String providerCode);

    /** 同步批次分页查询（按同步日期区间/状态/数据源过滤，倒序） */
    IPage<MdExchangeRateSync> selectSyncPage(IPage<MdExchangeRateSync> page, @Param("q") ExchangeRateQuery query);
}
