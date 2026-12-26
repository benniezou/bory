package com.bory.fms.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.asset.domain.AssetComputerConfigHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 电脑配置变更历史 Mapper
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface AssetComputerConfigHistoryMapper extends BaseMapper<AssetComputerConfigHistory>
{
}
