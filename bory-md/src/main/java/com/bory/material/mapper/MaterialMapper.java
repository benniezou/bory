package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.Material;

/**
 * 物料主档Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 逻辑删除走 del_flag（全局 0 存在 / 2 删除），由实体上的 @TableLogic 启用。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface MaterialMapper extends BaseMapper<Material>
{
}
