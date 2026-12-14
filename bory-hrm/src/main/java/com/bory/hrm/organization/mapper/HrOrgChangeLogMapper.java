package com.bory.hrm.organization.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.organization.domain.HrOrgChangeLog;

import org.apache.ibatis.annotations.Mapper;

/**
 * 组织变更审计 Mapper（只追加，无 update/delete 业务入口）。
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrOrgChangeLogMapper extends BaseMapper<HrOrgChangeLog>
{
}
