package com.bory.gad.site.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 地点用途配置实体，对应数据库表 gad_site_usage
 * <p>
 * 一个地点支持多用途，但「主要用途」有且仅有一条：
 * 主用途记录的 primary_guard 固定为 1，非主用途取递增正整数，
 * 配合唯一键 (site_id, primary_guard, del_flag) 在库层兜住「一地一主用途」。
 * 保存时整体软删后重建，不做差量更新。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("gad_site_usage")
public class SiteUsage extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID（库表自增） */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 地点ID（gad_site.id） */
    private Long siteId;

    /** 用途编码：WAREHOUSE/ZONE/BIN/PRODUCTION/EQUIPMENT/OFFICE/SAFETY/IT_EQUIPMENT/GENERAL */
    private String usageCode;

    /** 是否主要用途：1 是，0 否 */
    private Integer isPrimary;

    /** 主用途唯一守卫键：主用途填 1，非主用途填递增正整数 */
    private Long primaryGuard;

    /** 状态：ENABLED 启用 / DISABLED 停用 */
    private String status;

    /** 删除标志：0 存在，2 删除（库列 del_flag） */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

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

    public Long getPrimaryGuard()
    {
        return primaryGuard;
    }

    public void setPrimaryGuard(Long primaryGuard)
    {
        this.primaryGuard = primaryGuard;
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

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("siteId", getSiteId())
                .append("usageCode", getUsageCode())
                .append("isPrimary", getIsPrimary())
                .append("primaryGuard", getPrimaryGuard())
                .append("status", getStatus())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
