package com.bory.hrm.organization.support;

import java.time.LocalDate;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.service.IOrganizationService;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;
import com.bory.system.organization.IOrgWriteGateway;

/**
 * 兼容层部门写网关实现：把 SysDept 写操作桥接到 HRM 组织域唯一写入口 IOrganizationService。
 * <p>D8：非组织域模块只读；bory-system 旧部门 API 的写路径也经此网关落到组织域事务。</p>
 *
 * @author bory
 * @date 2026-12-15
 */
@Service
public class HrmOrgWriteGatewayAdapter implements IOrgWriteGateway
{
    private static final String ACTIVE = "ACTIVE";
    private static final String INACTIVE = "INACTIVE";
    private static final String DEFAULT_ORG_TYPE = "DEPARTMENT";

    private final IOrganizationService organizationService;

    private final IOrgReadService orgReadService;

    public HrmOrgWriteGatewayAdapter(IOrganizationService organizationService, IOrgReadService orgReadService)
    {
        this.organizationService = organizationService;
        this.orgReadService = orgReadService;
    }

    @Override
    public int insertDept(SysDept dept)
    {
        Long operatorId = requireOperator();
        if (dept.getParentId() == null || dept.getParentId() == 0L)
        {
            throw new ServiceException("上级部门不能为空");
        }
        HrOrg org = new HrOrg();
        org.setParentId(dept.getParentId());
        org.setOrgCode(trimToNull(dept.getDeptCode()));
        org.setOrgName(dept.getDeptName() == null ? null : dept.getDeptName().trim());
        org.setOrgType(DEFAULT_ORG_TYPE);
        org.setSortOrder(dept.getOrderNum());
        org.setEffectiveStart(LocalDate.now());
        org.setStatus(mapStatus(dept.getStatus(), ACTIVE));
        org.setRemark(dept.getRemark());
        HrOrg created = organizationService.create(org, null, operatorId);
        dept.setDeptId(created.getId());
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDept(SysDept dept)
    {
        Long operatorId = requireOperator();
        Long deptId = dept.getDeptId();
        if (deptId == null)
        {
            throw new ServiceException("部门ID不能为空");
        }
        HrOrg existing = organizationService.getInfo(deptId);
        Long effectiveParentId = existing.getParentId();
        Long newParentId = dept.getParentId();
        if (newParentId != null && newParentId != 0L && !Objects.equals(newParentId, existing.getParentId()))
        {
            organizationService.move(deptId, newParentId, null, operatorId);
            effectiveParentId = newParentId;
        }
        String targetStatus = null;
        if (StringUtils.isNotEmpty(dept.getStatus()))
        {
            targetStatus = mapStatus(dept.getStatus(), existing.getStatus());
            if (!Objects.equals(targetStatus, existing.getStatus()))
            {
                organizationService.changeStatus(deptId, targetStatus, null, operatorId);
            }
        }
        HrOrg toUpdate = copyOf(existing);
        if (dept.getDeptName() != null)
        {
            toUpdate.setOrgName(dept.getDeptName().trim());
        }
        if (dept.getOrderNum() != null)
        {
            toUpdate.setSortOrder(dept.getOrderNum());
        }
        if (dept.getRemark() != null)
        {
            toUpdate.setRemark(dept.getRemark());
        }
        organizationService.update(toUpdate, null, operatorId);
        if (ACTIVE.equals(targetStatus))
        {
            activateAncestors(effectiveParentId, operatorId);
        }
        return 1;
    }

    @Override
    public int deleteDept(Long deptId)
    {
        Long operatorId = requireOperator();
        organizationService.delete(deptId, operatorId);
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDeptSort(String[] deptIds, String[] orderNums)
    {
        Long operatorId = requireOperator();
        if (deptIds == null || orderNums == null || deptIds.length != orderNums.length)
        {
            throw new ServiceException("保存排序异常，请联系管理员");
        }
        for (int i = 0; i < deptIds.length; i++)
        {
            Long deptId;
            Integer orderNum;
            try
            {
                deptId = Long.valueOf(deptIds[i].trim());
                orderNum = Integer.valueOf(orderNums[i].trim());
            }
            catch (RuntimeException e)
            {
                throw new ServiceException("保存排序异常，请联系管理员");
            }
            HrOrg existing = organizationService.getInfo(deptId);
            existing.setSortOrder(orderNum);
            organizationService.update(existing, null, operatorId);
        }
    }

    /** 兼容旧行为：启用子部门时自动启用其上级部门。 */
    private void activateAncestors(Long parentId, Long operatorId)
    {
        Long cursor = parentId;
        while (cursor != null)
        {
            PlatformOrg parent = orgReadService.getById(cursor);
            if (parent == null)
            {
                return;
            }
            if (!ACTIVE.equals(parent.getStatus()))
            {
                organizationService.changeStatus(parent.getId(), ACTIVE, null, operatorId);
            }
            cursor = parent.getParentId();
        }
    }

    private static HrOrg copyOf(HrOrg source)
    {
        HrOrg target = new HrOrg();
        target.setId(source.getId());
        target.setCompanyId(source.getCompanyId());
        target.setParentId(source.getParentId());
        target.setOrgCode(source.getOrgCode());
        target.setOrgName(source.getOrgName());
        target.setOrgType(source.getOrgType());
        target.setManagerEmployeeId(source.getManagerEmployeeId());
        target.setSortOrder(source.getSortOrder());
        target.setEffectiveStart(source.getEffectiveStart());
        target.setEffectiveEnd(source.getEffectiveEnd());
        target.setStatus(source.getStatus());
        target.setRemark(source.getRemark());
        target.setShortName(source.getShortName());
        target.setAlias(source.getAlias());
        target.setOrgCategory(source.getOrgCategory());
        target.setShowInOrg(source.getShowInOrg());
        target.setIsAccountingOrg(source.getIsAccountingOrg());
        target.setOwnerUserId(source.getOwnerUserId());
        target.setDisplayLevel(source.getDisplayLevel());
        return target;
    }

    private static String mapStatus(String legacyStatus, String defaultStatus)
    {
        if (StringUtils.isEmpty(legacyStatus))
        {
            return defaultStatus;
        }
        if ("1".equals(legacyStatus) || INACTIVE.equalsIgnoreCase(legacyStatus))
        {
            return INACTIVE;
        }
        return ACTIVE;
    }

    private static String trimToNull(String value)
    {
        if (value == null)
        {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static Long requireOperator()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (RuntimeException e)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
