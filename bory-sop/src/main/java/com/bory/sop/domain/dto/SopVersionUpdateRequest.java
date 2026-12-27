package com.bory.sop.domain.dto;

import java.util.Date;

/**
 * 版本属性更新请求（仅 DRAFT 版本可改：生效/失效时间、变更说明）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class SopVersionUpdateRequest
{
    /** 计划生效时间（送审必填，可先留空后补） */
    private Date effectiveTime;

    /** 计划失效时间（空=长期有效） */
    private Date expireTime;

    /** 变更说明 */
    private String changeReason;

    public Date getEffectiveTime()
    {
        return effectiveTime;
    }

    public void setEffectiveTime(Date effectiveTime)
    {
        this.effectiveTime = effectiveTime;
    }

    public Date getExpireTime()
    {
        return expireTime;
    }

    public void setExpireTime(Date expireTime)
    {
        this.expireTime = expireTime;
    }

    public String getChangeReason()
    {
        return changeReason;
    }

    public void setChangeReason(String changeReason)
    {
        this.changeReason = changeReason;
    }
}
