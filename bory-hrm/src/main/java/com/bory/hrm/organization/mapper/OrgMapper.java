package com.bory.hrm.organization.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.organization.domain.Org;

import org.apache.ibatis.annotations.Mapper;

/**
 * 组织主档 Mapper。
 * <p>
 * 单表读写（分页/树/按ID查询/逻辑删除）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper
 * 完成；结构并发控制走 OrgStructureLockMapper，闭包行维护走 OrgClosureMapper。
 * 本 Mapper 的 XML 因此保持空壳（仅登记命名空间），不在 XML 里复制 MP 已覆盖的语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface OrgMapper extends BaseMapper<Org>
{
}
