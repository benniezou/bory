package com.bory.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mold.domain.MoldProduct;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 模具适用产品 Mapper
 * <p>
 * 物理删除（design §4.1）；同一 (mold_id, material_id, bom_key) 由唯一键
 * uk_mold_material_bom 兜底，bom_key 为库侧生成列。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldProductMapper extends BaseMapper<MoldProduct>
{
    /**
     * 删除模具时随主档同事务物理清理关联行。
     */
    @Delete("DELETE FROM mold_product WHERE mold_id = #{moldId}")
    int deleteByMoldId(@Param("moldId") Long moldId);
}
