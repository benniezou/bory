package com.bory.system.service.impl;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.bory.system.domain.PlatformOrg;
import com.bory.system.mapper.PlatformOrgReadMapper;
import com.bory.system.organization.IOrgReadService;

/**
 * 平台统一只读组织服务实现（D8）。
 * <p>公司维度取 bory.hrm.company-id（默认 1）；所有 SQL 都能显式带 company_id + del_flag='0'。</p>
 *
 * @author bory
 * @date 2026-12-15
 */
@Service
public class PlatformOrgReadServiceImpl implements IOrgReadService
{
    @Autowired
    private PlatformOrgReadMapper mapper;

    @Value("${bory.hrm.company-id:1}")
    private Long companyId;

    private Long currentCompanyId()
    {
        return companyId == null ? 1L : companyId;
    }

    @Override
    public PlatformOrg getById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        return mapper.selectById(currentCompanyId(), id);
    }

    @Override
    public List<PlatformOrg> listByIds(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Collections.emptyList();
        }
        return mapper.selectByIds(currentCompanyId(), ids);
    }

    @Override
    public PlatformOrg getByCode(String orgCode)
    {
        if (orgCode == null || orgCode.trim().isEmpty())
        {
            return null;
        }
        return mapper.selectByCode(currentCompanyId(), orgCode.trim());
    }

    @Override
    public PlatformOrg getRoot()
    {
        return mapper.selectRoot(currentCompanyId());
    }

    @Override
    public List<PlatformOrg> listChildren(Long parentId)
    {
        return mapper.selectChildren(currentCompanyId(), parentId);
    }

    @Override
    public List<PlatformOrg> listSubtree(Long orgId, boolean includeSelf)
    {
        if (orgId == null)
        {
            return Collections.emptyList();
        }
        return mapper.selectSubtree(currentCompanyId(), orgId, includeSelf);
    }

    @Override
    public List<Long> listSubtreeIds(Long orgId, boolean includeSelf)
    {
        if (orgId == null)
        {
            return Collections.emptyList();
        }
        return mapper.selectSubtreeIds(currentCompanyId(), orgId, includeSelf);
    }

    @Override
    public List<PlatformOrg> list(PlatformOrg query)
    {
        return mapper.selectList(currentCompanyId(), query);
    }

    @Override
    public List<PlatformOrg> listAll()
    {
        return mapper.selectAll(currentCompanyId());
    }
}
