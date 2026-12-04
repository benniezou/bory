package com.bory.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.asset.domain.AssetCapitalization;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 待转固池 Mapper
 *
 * @author bory
 * @date 2026-12-04
 */
@Mapper
public interface AssetCapitalizationMapper extends BaseMapper<AssetCapitalization>
{
    /**
     * 转固确认/放弃前锁池行，防并发超量转固。
     * <p>不过滤 del_flag（本表无逻辑删除）；审计列另起别名回填，否则自定义 SELECT * 不映射 gmtCreate/gmtModified。</p>
     */
    @Select("SELECT *, create_time AS gmt_create, update_time AS gmt_modified "
            + "FROM asset_capitalization WHERE id = #{id} FOR UPDATE")
    AssetCapitalization selectByIdForUpdate(@Param("id") Long id);
}
