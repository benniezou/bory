package com.bory.system.domain;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 平台级组织只读视图（来源 hr_org，统一按 company_id + del_flag='0' 过滤）。
 * <p>供 ERP/MES/PMC/AMS/QMS/FMS/PLM 等模块跨模块读取，不允许各模块直连 hr_org/sys_dept。</p>
 *
 * @author bory
 * @date 2026-12-15
 */
public class PlatformOrg implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long companyId;
    private Long parentId;
    private String orgCode;
    private String orgName;
    private String orgType;
    private String shortName;
    private String alias;
    private String orgCategory;
    private Integer showInOrg;
    private Integer isAccountingOrg;
    private Long ownerUserId;
    private String displayLevel;
    private Long managerEmployeeId;
    private Integer sortOrder;
    private LocalDate effectiveStart;
    private LocalDate effectiveEnd;
    private String status;
    private String delFlag;
    private String createBy;
    private String updateBy;
    private String remark;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }

    public String getOrgCode()
    {
        return orgCode;
    }

    public void setOrgCode(String orgCode)
    {
        this.orgCode = orgCode;
    }

    public String getOrgName()
    {
        return orgName;
    }

    public void setOrgName(String orgName)
    {
        this.orgName = orgName;
    }

    public String getOrgType()
    {
        return orgType;
    }

    public void setOrgType(String orgType)
    {
        this.orgType = orgType;
    }

    public String getShortName()
    {
        return shortName;
    }

    public void setShortName(String shortName)
    {
        this.shortName = shortName;
    }

    public String getAlias()
    {
        return alias;
    }

    public void setAlias(String alias)
    {
        this.alias = alias;
    }

    public String getOrgCategory()
    {
        return orgCategory;
    }

    public void setOrgCategory(String orgCategory)
    {
        this.orgCategory = orgCategory;
    }

    public Integer getShowInOrg()
    {
        return showInOrg;
    }

    public void setShowInOrg(Integer showInOrg)
    {
        this.showInOrg = showInOrg;
    }

    public Integer getIsAccountingOrg()
    {
        return isAccountingOrg;
    }

    public void setIsAccountingOrg(Integer isAccountingOrg)
    {
        this.isAccountingOrg = isAccountingOrg;
    }

    public Long getOwnerUserId()
    {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId)
    {
        this.ownerUserId = ownerUserId;
    }

    public String getDisplayLevel()
    {
        return displayLevel;
    }

    public void setDisplayLevel(String displayLevel)
    {
        this.displayLevel = displayLevel;
    }

    public Long getManagerEmployeeId()
    {
        return managerEmployeeId;
    }

    public void setManagerEmployeeId(Long managerEmployeeId)
    {
        this.managerEmployeeId = managerEmployeeId;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
    }

    public LocalDate getEffectiveStart()
    {
        return effectiveStart;
    }

    public void setEffectiveStart(LocalDate effectiveStart)
    {
        this.effectiveStart = effectiveStart;
    }

    public LocalDate getEffectiveEnd()
    {
        return effectiveEnd;
    }

    public void setEffectiveEnd(LocalDate effectiveEnd)
    {
        this.effectiveEnd = effectiveEnd;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }

    public String getCreateBy()
    {
        return createBy;
    }

    public void setCreateBy(String createBy)
    {
        this.createBy = createBy;
    }

    public String getUpdateBy()
    {
        return updateBy;
    }

    public void setUpdateBy(String updateBy)
    {
        this.updateBy = updateBy;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
