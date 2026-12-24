package com.bory.gad.site.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 地点用途配置 DTO
 * <p>
 * 保存时整表重建：列表里必须且只能有一条 isPrimary=1 的记录。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class SiteUsageDTO
{
    /** 用途配置ID（保存时由后端重建，入参忽略） */
    private Long id;

    /** 地点ID（由路径参数传入） */
    private Long siteId;

    /** 用途编码 */
    @NotBlank(message = "用途编码不能为空")
    private String usageCode;

    /** 是否主要用途：1 是，0 否 */
    @NotNull(message = "是否主要用途不能为空")
    private Integer isPrimary;

    /** 状态：ENABLED 启用 / DISABLED 停用 */
    private String status = "ENABLED";

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getSiteId()
    {
        return siteId;
    }

    public void setSiteId(Long siteId)
    {
        this.siteId = siteId;
    }

    public String getUsageCode()
    {
        return usageCode;
    }

    public void setUsageCode(String usageCode)
    {
        this.usageCode = usageCode;
    }

    public Integer getIsPrimary()
    {
        return isPrimary;
    }

    public void setIsPrimary(Integer isPrimary)
    {
        this.isPrimary = isPrimary;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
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
