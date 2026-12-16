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

    /** 主要用途：WAREHOUSE仓库/ZONE库区/BIN库位/PRODUCTION产线/EQUIPMENT设备点/OFFICE办公/SAFETY消防/IT_EQUIPMENT信息设备/GENERAL通用 */
    private String primaryUsage;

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
