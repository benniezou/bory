package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.MaterialBomSubstitute;

/**
 * BOM替代料Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 表无 del_flag 列，删除为物理删除（随子件行整表替换）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface MaterialBomSubstituteMapper extends BaseMapper<MaterialBomSubstitute>
{
}
