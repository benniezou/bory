package com.bory.qc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qc.domain.QcInspStockLink;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验批与库存余额桥接 Mapper
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface QcInspStockLinkMapper extends BaseMapper<QcInspStockLink>
{
}
