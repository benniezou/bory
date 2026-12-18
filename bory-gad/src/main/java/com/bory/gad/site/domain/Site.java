package com.bory.gad.site.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import java.math.BigDecimal;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 公司地点主档实体，对应数据库表 site
 * <p>
 * 树形结构用物化路径维护：node_path 形如 /0/1/5/，node_level 从 1 开始；
 * 节点移动时整棵子树的路径与层级由 SiteMapper.updateDescendantPaths 批量重算。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），与全局配置口径一致，@TableLogic 不另写取值。
 * 审计字段 createBy/gmtCreate/updateBy/gmtModified 与 remark 来自 BaseEntity。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("site")
public class Site extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID（库表自增） */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 地点编码（全局唯一，业务引用建议固化 ID + 编码快照） */
    private String siteCode;

    /** 地点名称 */
    private String siteName;

    /** 父节点ID，根节点为 0 */
    private Long parentId;

    /** 物化路径，格式如 /0/1/5/ */
    private String nodePath;

    /** 树层级（1:厂区/园区, 2:楼宇/区域, 3:库区/产线/房间, 4:库位/工位/点位） */
    private Integer nodeLevel;

    /** 同级排序号 */
    private Integer sortOrder;

    /** 主要用途：WAREHOUSE/ZONE/BIN/PRODUCTION/EQUIPMENT/OFFICE/MEETING/TRAINING/DORMITORY/DUTY/SAFETY/IT_EQUIPMENT/GENERAL；系统顶级根为 SYSTEM */
    private String primaryUsage;

    /** 所属顶级领域：OFFICE/WAREHOUSE/DUTY/DORMITORY/PRODUCTION，由顶级领域根决定并向下继承 */
    private String domainCode;

    /** 物理结构类型：BUILDING/FLOOR/AREA/ROOM/WORKSHOP/LINE/CELL/STATION/DOCK/UTILITY/WAREHOUSE/ZONE/BIN/OTHER */
    private String locationType;

    /** 业务选择器是否可选：1=可选；系统顶级根固定为 0 */
    private Integer isSelectable;

    /** 二维码信息存储内容（最多 32 字符，手工录入，不自动生成；仅可选业务节点使用） */
    private String qrContent;

    /** 经度（WGS84，可选） */
    private BigDecimal longitude;

    /** 纬度（WGS84，可选） */
    private BigDecimal latitude;

    /** 物理地址或位置描述 */
    private String address;

    /** 负责人 */
    private String managerName;

    /** 状态：ENABLED 启用 / DISABLED 停用 */
    private String status;

    /** 删除标志：0 存在，2 删除（库列 del_flag，取值域走全局 logic-delete-value） */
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

    public String getSiteCode()
    {
        return siteCode;
    }

    public void setSiteCode(String siteCode)
    {
        this.siteCode = siteCode;
    }

    public String getSiteName()
    {
        return siteName;
    }

    public void setSiteName(String siteName)
    {
        this.siteName = siteName;
    }

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }

    public String getNodePath()
    {
        return nodePath;
    }

    public void setNodePath(String nodePath)
    {
        this.nodePath = nodePath;
    }

    public Integer getNodeLevel()
    {
        return nodeLevel;
    }

    public void setNodeLevel(Integer nodeLevel)
    {
        this.nodeLevel = nodeLevel;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
    }

    public String getPrimaryUsage()
    {
        return primaryUsage;
    }

    public void setPrimaryUsage(String primaryUsage)
    {
        this.primaryUsage = primaryUsage;
    }

    public String getDomainCode()
    {
        return domainCode;
    }

    public void setDomainCode(String domainCode)
    {
        this.domainCode = domainCode;
    }

    public String getLocationType()
    {
        return locationType;
    }

    public void setLocationType(String locationType)
    {
        this.locationType = locationType;
    }

    public Integer getIsSelectable()
    {
        return isSelectable;
    }

    public void setIsSelectable(Integer isSelectable)
    {
        this.isSelectable = isSelectable;
    }

    public String getQrContent()
    {
        return qrContent;
    }

    public void setQrContent(String qrContent)
    {
        this.qrContent = qrContent;
    }

    public BigDecimal getLongitude()
    {
        return longitude;
    }

    public void setLongitude(BigDecimal longitude)
    {
        this.longitude = longitude;
    }

    public BigDecimal getLatitude()
    {
        return latitude;
    }

    public void setLatitude(BigDecimal latitude)
    {
        this.latitude = latitude;
    }

    public String getAddress()
    {
        return address;
    }

    public void setAddress(String address)
    {
        this.address = address;
    }

    public String getManagerName()
    {
        return managerName;
    }

    public void setManagerName(String managerName)
    {
        this.managerName = managerName;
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
                .append("siteCode", getSiteCode())
                .append("siteName", getSiteName())
                .append("parentId", getParentId())
                .append("nodePath", getNodePath())
                .append("nodeLevel", getNodeLevel())
                .append("sortOrder", getSortOrder())
                .append("primaryUsage", getPrimaryUsage())
                .append("domainCode", getDomainCode())
                .append("locationType", getLocationType())
                .append("isSelectable", getIsSelectable())
                .append("qrContent", getQrContent())
                .append("longitude", getLongitude())
                .append("latitude", getLatitude())
                .append("address", getAddress())
                .append("managerName", getManagerName())
                .append("status", getStatus())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
