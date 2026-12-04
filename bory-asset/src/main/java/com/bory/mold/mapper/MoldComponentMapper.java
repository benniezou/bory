package com.bory.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mold.domain.MoldComponent;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 模具组件档案 Mapper
 * <p>
 * 物理删除（design §4.1）；唯一键 uk_mold_component(mold_id, component_code)。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldComponentMapper extends BaseMapper<MoldComponent>
{
    /**
     * 删除模具时随主档同事务物理清理关联行。
     */
    @Delete("DELETE FROM mold_component WHERE mold_id = #{moldId}")
    int deleteByMoldId(@Param("moldId") Long moldId);
}
