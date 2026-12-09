package com.bory.exchange.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.exchange.domain.MdExchangeRateSyncDetail;
import org.apache.ibatis.annotations.Param;

/**
 * 汇率同步明细 Mapper。
 *
 * @author bory
 */
public interface MdExchangeRateSyncDetailMapper extends BaseMapper<MdExchangeRateSyncDetail>
{
    /** 批次下的全部币种明细，按币种排序 */
    List<MdExchangeRateSyncDetail> selectBySyncId(@Param("syncId") Long syncId);
}
