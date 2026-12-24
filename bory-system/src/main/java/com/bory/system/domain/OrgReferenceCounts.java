package com.bory.system.domain;

import java.io.Serializable;

/**
 * 组织跨模块引用计数（删除前校验）。
 *
 * @author bory
 * @date 2026-12-15
 */
public class OrgReferenceCounts implements Serializable
{
    private static final long serialVersionUID = 1L;

    private long sysUser;
    private long assetInfo;
    private long invBorrowBalance;
    private long purchaseRequisition;
    private long pmProject;
    private long pmProjectMember;
    private long sysRoleDept;

    public long total()
    {
        return sysUser + assetInfo + invBorrowBalance + purchaseRequisition
                + pmProject + pmProjectMember + sysRoleDept;
    }

    public long getSysUser()
    {
        return sysUser;
    }

    public void setSysUser(long sysUser)
    {
        this.sysUser = sysUser;
    }

    public long getAssetInfo()
    {
        return assetInfo;
    }

    public void setAssetInfo(long assetInfo)
    {
        this.assetInfo = assetInfo;
    }

    public long getInvBorrowBalance()
    {
        return invBorrowBalance;
    }

    public void setInvBorrowBalance(long invBorrowBalance)
    {
        this.invBorrowBalance = invBorrowBalance;
    }

    public long getPurchaseRequisition()
    {
        return purchaseRequisition;
    }

    public void setPurchaseRequisition(long purchaseRequisition)
    {
        this.purchaseRequisition = purchaseRequisition;
    }

    public long getPmProject()
    {
        return pmProject;
    }

    public void setPmProject(long pmProject)
    {
        this.pmProject = pmProject;
    }

    public long getPmProjectMember()
    {
        return pmProjectMember;
    }

    public void setPmProjectMember(long pmProjectMember)
    {
        this.pmProjectMember = pmProjectMember;
    }

    public long getSysRoleDept()
    {
        return sysRoleDept;
    }

    public void setSysRoleDept(long sysRoleDept)
    {
        this.sysRoleDept = sysRoleDept;
    }
}
