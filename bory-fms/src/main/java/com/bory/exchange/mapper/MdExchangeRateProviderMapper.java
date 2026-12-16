package com.bory.exchange.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.exchange.domain.MdExchangeRateProvider;
import org.apache.ibatis.annotations.Param;

/**
 * 汇率数据源配置 Mapper。
 *
 * @author bory
 */
public interface MdExchangeRateProviderMapper extends BaseMapper<MdExchangeRateProvider>
{
    /** 启用状态的数据源，按 priority 升序（数值越小越优先） */
    List<MdExchangeRateProvider> selectEnabledProviders();

    /** 按编码查询数据源 */
    MdExchangeRateProvider selectByCode(@Param("providerCode") String providerCode);
}
