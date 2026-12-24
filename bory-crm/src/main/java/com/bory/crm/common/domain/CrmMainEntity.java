package com.bory.crm.common.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.Version;

/**
 * CRM 主表公共基类：在审计字段基础上增加乐观锁版本号。
 */
public abstract class CrmMainEntity extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @Version
    @TableField("version")
    private Integer version;

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
