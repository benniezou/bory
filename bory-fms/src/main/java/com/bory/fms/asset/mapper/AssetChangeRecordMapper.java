package com.bory.fms.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.asset.domain.AssetChangeRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 资产变更记录 Mapper
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface AssetChangeRecordMapper extends BaseMapper<AssetChangeRecord>
{
}
