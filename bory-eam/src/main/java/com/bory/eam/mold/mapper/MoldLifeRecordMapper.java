package com.bory.eam.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.eam.mold.domain.MoldLifeRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 模具寿命台账 Mapper（只追加，不提供更新/删除入口）
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldLifeRecordMapper extends BaseMapper<MoldLifeRecord>
{
}
