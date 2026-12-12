package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.Material;
import org.apache.ibatis.annotations.Param;

/**
 * 物料主档Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成。
 * 逻辑删除走 del_flag（全局 0 存在 / 2 删除），由实体上的 @TableLogic 启用。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface MaterialMapper extends BaseMapper<Material>
{
    /**
     * 取号守卫（Q062 / BORY-12-0135）：查指定编码前缀下存量最大流水。
     * 逻辑删除行不排除——删号不释放唯一键，口径同 Q048 selectMaxMoSerial。
     *
     * @param prefix 编码前缀（如 MAT-202612-，流水段之前）
     * @return 该前缀下最大流水，无存量返回 null
     */
    Long selectMaxMaterialSerial(@Param("prefix") String prefix);
}
