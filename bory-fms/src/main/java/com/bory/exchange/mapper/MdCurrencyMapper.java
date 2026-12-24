package com.bory.exchange.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.exchange.domain.MdCurrency;
import org.apache.ibatis.annotations.Param;

/**
 * 币种档案 Mapper。
 * <p>
 * 单表 CRUD 由 MyBatis-Plus BaseMapper 提供；
 * 启用币种列表按 sort_order 排序，供下拉与同步候选集使用。
 * </p>
 *
 * @author bory
 */
public interface MdCurrencyMapper extends BaseMapper<MdCurrency>
{
    /** 启用状态的币种，按 sort_order 升序 */
    List<MdCurrency> selectEnabledList();

    /** 按 ISO 编码查询（含停用） */
    MdCurrency selectByCode(@Param("currencyCode") String currencyCode);
}
