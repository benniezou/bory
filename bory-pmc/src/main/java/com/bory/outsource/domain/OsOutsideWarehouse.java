package com.bory.outsource.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 供应商外协仓映射表，对应数据库表 os_outside_warehouse。
 * <p>
 * 供应商外协仓配置：warehouse_site_id 为标识该外协仓的 site.id（usage=WAREHOUSE），全表唯一。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_outside_warehouse")
public class OsOutsideWarehouse extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    private String supplierName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    private String warehouseName;

    private String status;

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

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public String getSupplierName()
    {
        return supplierName;
    }

    public void setSupplierName(String supplierName)
    {
        this.supplierName = supplierName;
    }

    public Long getWarehouseSiteId()
    {
        return warehouseSiteId;
    }

    public void setWarehouseSiteId(Long warehouseSiteId)
    {
        this.warehouseSiteId = warehouseSiteId;
    }

    public String getWarehouseName()
    {
        return warehouseName;
    }

    public void setWarehouseName(String warehouseName)
    {
        this.warehouseName = warehouseName;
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
}
