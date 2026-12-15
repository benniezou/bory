package com.bory.system.organization;

/**
 * 组织域受控同步单行入参（纯 Java）。
 */
public class OrgSyncRow
{
    private Long id;
    private String orgName;
    private Long parentId;
    private String status;

    public OrgSyncRow()
    {
    }

    public OrgSyncRow(Long id, String orgName, Long parentId, String status)
    {
        this.id = id;
        this.orgName = orgName;
        this.parentId = parentId;
        this.status = status;
    }

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getOrgName()
    {
        return orgName;
    }

    public void setOrgName(String orgName)
    {
        this.orgName = orgName;
    }

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }
}
