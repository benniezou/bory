package com.bory.gad.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.asset.domain.AssetDepreciation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 折旧批次 Mapper
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface AssetDepreciationMapper extends BaseMapper<AssetDepreciation>
{
    /**
     * 冲销前锁批次行，防止并发下重复冲销。
     * <p>审计列另起别名回填：SELECT * 下 create_time/update_time 不会被自动映射到
     * BaseEntity 的 gmtCreate/gmtModified。</p>
     */
    AssetDepreciation selectByIdForUpdate(@Param("id") Long id);
}
