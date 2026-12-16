package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.MaterialBomEcnLog;

/**
 * BOM工程变更记录Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 工程变更记录是只增不改的审计链，表无 del_flag 列。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface MaterialBomEcnLogMapper extends BaseMapper<MaterialBomEcnLog>
{
}
