package com.bory.material.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.material.domain.MaterialAuditFlow;

/**
 * 物料主档审核流水Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 审核流水是只增不改的审计链（Q056 / BORY-12-0129），表无 del_flag 列。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
public interface MaterialAuditFlowMapper extends BaseMapper<MaterialAuditFlow>
{
}
