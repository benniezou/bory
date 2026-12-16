package com.bory.gad.site.domain.vo;

import com.bory.common.annotation.Excel;

/**
 * 地点档案 Excel 导入导出对象
 * <p>
 * 导出与模板共用同一组列，保证「导出 → 编辑 → 导入」可直接往返；
 * 上级关系用 parentCode 表达（留空为顶级节点），导入时按编码解析父节点，
 * 因此导入文件内上级行可以排在子行之后，服务端会多轮重试直到父级就绪。
 * 主要用途 / 状态导出为业务码，导入同时兼容业务码与中文名称。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class SiteExcelVO
{
    /** 地点编码（导入时的匹配键，不可用于改码） */
    @Excel(name = "地点编码", sort = 1, width = 22)
    private String siteCode;

    /** 地点名称 */
    @Excel(name = "地点名称", sort = 2, width = 24)
    private String siteName;

    /** 上级地点编码：新增时留空建为顶级节点，覆盖更新时留空保持原上级 */
    @Excel(name = "上级编码", sort = 3, width = 22)
    private String parentCode;

    /** 主要用途：WAREHOUSE/ZONE/BIN/PRODUCTION/EQUIPMENT/OFFICE/SAFETY/IT_EQUIPMENT/GENERAL */
    @Excel(name = "主要用途", sort = 4, width = 16)
    private String primaryUsage;

    /** 状态：ENABLED 启用 / DISABLED 停用，留空时新增默认启用、更新保持原值 */
    @Excel(name = "状态", sort = 5, width = 12)
    private String status;

    /** 同级排序号 */
    @Excel(name = "排序号", sort = 6, width = 10)
    private Integer sortOrder;

    /** 物理地址或位置描述 */
    @Excel(name = "物理位置", sort = 7, width = 32)
    private String address;

    /** 负责人 */
    @Excel(name = "负责人", sort = 8, width = 16)
    private String managerName;

    /** 备注 */
    @Excel(name = "备注", sort = 9, width = 32)
    private String remark;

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

    public String getParentCode()
    {
        return parentCode;
    }

    public void setParentCode(String parentCode)
    {
        this.parentCode = parentCode;
    }

    public String getPrimaryUsage()
    {
        return primaryUsage;
    }

    public void setPrimaryUsage(String primaryUsage)
    {
        this.primaryUsage = primaryUsage;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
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

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
