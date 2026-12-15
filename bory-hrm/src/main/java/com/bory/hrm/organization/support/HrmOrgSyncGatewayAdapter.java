package com.bory.hrm.organization.support;

import java.util.Locale;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.service.IOrganizationService;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;
import com.bory.system.organization.IOrgSyncGateway;
import com.bory.system.organization.OrgSyncOutcome;
import com.bory.system.organization.OrgSyncRow;

/**
 * 组织域受控同步网关实现：数据同步对 hr_org 的写入统一经 IOrganizationService 落库，
 * 维护闭包/结构版本/变更日志；目标组织不存在或已删除时跳过（不新建、不复活）。
 *
 * @author bory
 * @date 2026-12-15
 */
@Service
public class HrmOrgSyncGatewayAdapter implements IOrgSyncGateway
{
    private static final String ACTIVE = "ACTIVE";
    private static final String INACTIVE = "INACTIVE";

    private final IOrganizationService organizationService;

    private final IOrgReadService orgReadService;

    public HrmOrgSyncGatewayAdapter(IOrganizationService organizationService, IOrgReadService orgReadService)
    {
        this.organizationService = organizationService;
        this.orgReadService = orgReadService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrgSyncOutcome syncOrg(OrgSyncRow row, Long operatorId)
    {
        if (row == null || row.getId() == null)
        {
            throw new ServiceException("组织同步缺少组织ID");
        }
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        PlatformOrg live = orgReadService.getById(row.getId());
        if (live == null)
        {
            return OrgSyncOutcome.SKIPPED;
        }
        String orgName = row.getOrgName() == null ? null : row.getOrgName().trim();
        if (StringUtils.isEmpty(orgName))
        {
            throw new ServiceException("组织名称不能为空");
        }
        String targetStatus = normalizeStatus(row.getStatus());
        HrOrg existing = organizationService.getInfo(row.getId());
        boolean changed = false;
        Long newParentId = row.getParentId();
        if (existing.getParentId() != null && newParentId != null && newParentId != 0L
                && !Objects.equals(newParentId, existing.getParentId()))
        {
            organizationService.move(row.getId(), newParentId, null, operatorId);
            existing.setParentId(newParentId);
            changed = true;
        }
        if (targetStatus != null && !targetStatus.equals(existing.getStatus()))
        {
            organizationService.changeStatus(row.getId(), targetStatus, null, operatorId);
            existing.setStatus(targetStatus);
            changed = true;
        }
        if (!Objects.equals(orgName, existing.getOrgName()))
        {
            HrOrg toUpdate = HrmOrgWriteGatewayAdapter.copyOf(existing);
            toUpdate.setOrgName(orgName);
            organizationService.update(toUpdate, null, operatorId);
            changed = true;
        }
        return changed ? OrgSyncOutcome.UPDATED : OrgSyncOutcome.UNCHANGED;
    }

    private static String normalizeStatus(String raw)
    {
        if (StringUtils.isEmpty(raw))
        {
            return null;
        }
        String s = raw.trim().toUpperCase(Locale.ROOT);
        if (ACTIVE.equals(s) || INACTIVE.equals(s))
        {
            return s;
        }
        throw new ServiceException("组织状态非法（仅支持 ACTIVE/INACTIVE）: " + raw);
    }
}
