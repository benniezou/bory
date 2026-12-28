package com.bory.sop.domain.vo;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 员工侧阅读签收候选 SOP（仅 ACTIVE 主档且当前有效版本 EFFECTIVE 的最小字段）。
 */
public class SopReadStandardVO
{
    /** 主档ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** SOP编号 */
    private String sopCode;

    /** 名称 */
    private String sopName;

    /** 当前有效版本指针 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long currentEffectiveVersionId;

    /** 当前有效版本号 */
    private String currentVersionNo;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getSopCode()
    {
        return sopCode;
    }

    public void setSopCode(String sopCode)
    {
        this.sopCode = sopCode;
    }

    public String getSopName()
    {
        return sopName;
    }

    public void setSopName(String sopName)
    {
        this.sopName = sopName;
    }

    public Long getCurrentEffectiveVersionId()
    {
        return currentEffectiveVersionId;
    }

    public void setCurrentEffectiveVersionId(Long currentEffectiveVersionId)
    {
        this.currentEffectiveVersionId = currentEffectiveVersionId;
    }

    public String getCurrentVersionNo()
    {
        return currentVersionNo;
    }

    public void setCurrentVersionNo(String currentVersionNo)
    {
        this.currentVersionNo = currentVersionNo;
    }
}
