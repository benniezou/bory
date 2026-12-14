package com.bory.hrm.organization.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * HRM 公司级组织结构锁 + 结构版本 + 根组织登记，对应 hr_org_structure_lock（一表三职责）。
 * <p>
 * 一行一公司：所有结构变更在同一事务内先对该公司行 SELECT ... FOR UPDATE，
 * 保证「单根」「版本 CAS」「闭包重建」三者并发安全。不继承 BaseEntity。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_org_structure_lock")
public class HrOrgStructureLock
{
    /** 公司ID（主键） */
    private Long companyId;

    /** 组织结构版本，每次结构变更 +1 */
    private Long version;

    /** 本公司唯一根组织ID；NULL = 尚未建立根 */
    private Long rootOrgId;

    /** 最后操作人 */
    private Long updateBy;

    /** 最后操作时间 */
    private LocalDateTime updateTime;

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Long getVersion()
    {
        return version;
    }

    public void setVersion(Long version)
    {
        this.version = version;
    }

    public Long getRootOrgId()
    {
        return rootOrgId;
    }

    public void setRootOrgId(Long rootOrgId)
    {
        this.rootOrgId = rootOrgId;
    }

    public Long getUpdateBy()
    {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy)
    {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime()
    {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime)
    {
        this.updateTime = updateTime;
    }
}
