package com.bory.system.service.impl;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.bory.system.domain.OrgReferenceCounts;
import com.bory.system.mapper.OrgReferenceMapper;
import com.bory.system.organization.IOrgReferenceService;

/**
 * 组织跨模块引用校验实现。
 *
 * @author bory
 * @date 2026-12-15
 */
@Service
public class OrgReferenceServiceImpl implements IOrgReferenceService
{
    @Autowired
    private OrgReferenceMapper mapper;

    @Override
    public OrgReferenceCounts countReferences(Long orgId)
    {
        OrgReferenceCounts counts = orgId == null ? null : mapper.countReferences(orgId);
        return counts == null ? new OrgReferenceCounts() : counts;
    }

    @Override
    public String describeReferences(OrgReferenceCounts counts)
    {
        if (counts == null)
        {
            return "";
        }
        List<String> parts = new ArrayList<>();
        add(parts, "用户", counts.getSysUser());
        add(parts, "资产", counts.getAssetInfo());
        add(parts, "借料台账", counts.getInvBorrowBalance());
        add(parts, "请购单", counts.getPurchaseRequisition());
        add(parts, "项目", counts.getPmProject());
        add(parts, "项目成员", counts.getPmProjectMember());
        add(parts, "角色数据权限", counts.getSysRoleDept());
        return String.join("、", parts);
    }

    private static void add(List<String> parts, String label, long count)
    {
        if (count > 0)
        {
            parts.add(label + " " + count + " 条");
        }
    }
}
