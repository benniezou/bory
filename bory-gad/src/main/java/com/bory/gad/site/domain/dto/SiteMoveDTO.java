package com.bory.gad.site.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 地点树节点移动 DTO
 * <p>
 * 移动到根节点时 targetParentId 传 0；后端会拦截「移到自身/子孙节点」与「移入停用节点」。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class SiteMoveDTO
{
    /** 待移动的地点ID */
    @NotNull(message = "地点ID不能为空")
    private Long siteId;

    /** 目标父节点ID，根节点为 0 */
    @NotNull(message = "目标父节点ID不能为空")
    private Long targetParentId;

    /** 移动后的同级排序号（不传保持原值） */
    private Integer sortOrder;

    /** 移动原因（写入审计日志） */
    @Size(max = 255, message = "移动原因长度不能超过255个字符")
    private String reason;

    public Long getSiteId()
    {
        return siteId;
    }

    public void setSiteId(Long siteId)
    {
        this.siteId = siteId;
    }

    public Long getTargetParentId()
    {
        return targetParentId;
    }

    public void setTargetParentId(Long targetParentId)
    {
        this.targetParentId = targetParentId;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
