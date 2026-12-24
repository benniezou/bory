package com.bory.system.mapper;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.bory.system.domain.PlatformOrg;

/**
 * 平台统一只读组织 Mapper（hr_org / hr_org_closure）。
 *
 * @author bory
 * @date 2026-12-15
 */
public interface PlatformOrgReadMapper
{
    PlatformOrg selectById(@Param("companyId") Long companyId, @Param("id") Long id);

    List<PlatformOrg> selectByIds(@Param("companyId") Long companyId, @Param("ids") Collection<Long> ids);

    PlatformOrg selectByCode(@Param("companyId") Long companyId, @Param("orgCode") String orgCode);

    PlatformOrg selectRoot(@Param("companyId") Long companyId);

    List<PlatformOrg> selectChildren(@Param("companyId") Long companyId, @Param("parentId") Long parentId);

    List<PlatformOrg> selectSubtree(@Param("companyId") Long companyId, @Param("orgId") Long orgId,
                                    @Param("includeSelf") boolean includeSelf);

    List<Long> selectSubtreeIds(@Param("companyId") Long companyId, @Param("orgId") Long orgId,
                                @Param("includeSelf") boolean includeSelf);

    List<PlatformOrg> selectList(@Param("companyId") Long companyId, @Param("query") PlatformOrg query);

    List<PlatformOrg> selectAll(@Param("companyId") Long companyId);
}
