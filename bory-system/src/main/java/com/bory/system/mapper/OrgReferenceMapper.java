package com.bory.system.mapper;

import org.apache.ibatis.annotations.Param;

import com.bory.system.domain.OrgReferenceCounts;

/**
 * 组织跨模块引用计数 Mapper。
 *
 * @author bory
 * @date 2026-12-15
 */
public interface OrgReferenceMapper
{
    OrgReferenceCounts countReferences(@Param("orgId") Long orgId);
}
