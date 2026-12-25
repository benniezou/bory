package com.bory.eam.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.eam.mold.domain.MoldStatusLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 模具状态历史 Mapper（只追加）
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldStatusLogMapper extends BaseMapper<MoldStatusLog>
{
}
