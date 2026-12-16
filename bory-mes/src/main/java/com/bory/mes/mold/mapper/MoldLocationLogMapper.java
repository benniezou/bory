package com.bory.mes.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.mold.domain.MoldLocationLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 模具位置变更记录 Mapper（只追加）
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldLocationLogMapper extends BaseMapper<MoldLocationLog>
{
}
