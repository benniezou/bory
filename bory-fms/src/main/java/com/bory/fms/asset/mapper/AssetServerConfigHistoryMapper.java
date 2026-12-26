package com.bory.fms.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.asset.domain.AssetServerConfigHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 服务器配置变更历史 Mapper
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface AssetServerConfigHistoryMapper extends BaseMapper<AssetServerConfigHistory>
{
}
