package com.bory.outsource.domain.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 外协仓映射保存入参：供应商与 WAREHOUSE 用途 site 一对一绑定。
 * <p>供应商名称与地点名称由服务端按 ID 解析回填，前端传入的同名字段不生效。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOutsideWarehouseSaveDTO
{
    /** 供应商 ID */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 外协仓地点 ID（site.primary_usage = WAREHOUSE） */
    @NotNull(message = "外协仓地点不能为空")
    private Long warehouseSiteId;

    /** 状态：ENABLED/DISABLED，空默认 ENABLED */
    private String status;

    /** 备注 */
    private String remark;

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public Long getWarehouseSiteId()
    {
        return warehouseSiteId;
    }

    public void setWarehouseSiteId(Long warehouseSiteId)
    {
        this.warehouseSiteId = warehouseSiteId;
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
