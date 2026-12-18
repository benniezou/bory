package com.bory.gad.site.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 地点新增/修改表单 DTO
 * <p>
 * 编码只在新增时生效，修改接口忽略该字段（编码不可变更）。
 * 新增时编码留空则自动生成（一级分配 A~Z 字母，下级为「上级编码 + 两位序号」），手工填写优先。
 * status 在修改时允许变更，后端会走与启停接口一致的父子守卫。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class SiteFormDTO
{
    /** 地点ID（修改时由路径参数传入，本字段仅回显用） */
    private Long id;

    /** 地点编码（全局唯一，新增时留空自动生成） */
    @Size(max = 48, message = "地点编码长度不能超过48个字符")
    private String siteCode;

    /** 地点名称 */
    @NotBlank(message = "地点名称不能为空")
    @Size(max = 120, message = "地点名称长度不能超过120个字符")
    private String siteName;

    /** 父节点ID，根节点为 0（新增顶级节点传 0 或留空） */
    private Long parentId;

    /** 所属领域：仅新增顶级节点（parentId=0）时必填；下级节点由上级继承并忽略该字段 */
    private String domainCode;

    /** 同级排序号 */
    private Integer sortOrder = 10;

    /** 主要用途 */
    @NotBlank(message = "主要用途不能为空")
    private String primaryUsage;

    /** 物理结构类型：BUILDING/FLOOR/.../OTHER（由父级类型约束） */
    @Size(max = 32, message = "物理类型长度不能超过32个字符")
    private String locationType;

    /** 二维码存储内容（最多 32 字符，手工录入） */
    @Size(max = 32, message = "二维码内容长度不能超过32个字符")
    private String qrContent;

    /** 经度（WGS84，可选） */
    private java.math.BigDecimal longitude;

    /** 纬度（WGS84，可选） */
    private java.math.BigDecimal latitude;

    /** 物理地址或位置描述 */
    @Size(max = 255, message = "物理位置长度不能超过255个字符")
    private String address;

    /** 负责人 */
    @Size(max = 64, message = "负责人长度不能超过64个字符")
    private String managerName;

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

    public String getDomainCode()
    {
        return domainCode;
    }

    public void setDomainCode(String domainCode)
    {
        this.domainCode = domainCode;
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

    public String getLocationType()
    {
        return locationType;
    }

    public void setLocationType(String locationType)
    {
        this.locationType = locationType;
    }

    public String getQrContent()
    {
        return qrContent;
    }

    public void setQrContent(String qrContent)
    {
        this.qrContent = qrContent;
    }

    public java.math.BigDecimal getLongitude()
    {
        return longitude;
    }

    public void setLongitude(java.math.BigDecimal longitude)
    {
        this.longitude = longitude;
    }

    public java.math.BigDecimal getLatitude()
    {
        return latitude;
    }

    public void setLatitude(java.math.BigDecimal latitude)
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

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
