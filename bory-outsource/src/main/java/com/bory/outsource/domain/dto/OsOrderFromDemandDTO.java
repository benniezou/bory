package com.bory.outsource.domain.dto;

import java.time.LocalDate;

/**
 * 来源建单入参：生产工单或 MRP 建议一键生成委外草稿。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderFromDemandDTO
{
    /** 来源类型：PRODUCTION_ORDER / MRP_SUGGESTION */
    private String sourceType;

    /** 来源单据ID */
    private Long sourceId;

    /** 供应商ID */
    private Long supplierId;

    /** 外协仓 site.id */
    private Long outWarehouseId;

    /** 收货仓 site.id */
    private Long inWarehouseId;

    /** 期望交付日期，空则取来源单据的计划日期 */
    private LocalDate expectedDate;

    /** 备注 */
    private String remark;

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Long getSourceId()
    {
        return sourceId;
    }

    public void setSourceId(Long sourceId)
    {
        this.sourceId = sourceId;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public Long getOutWarehouseId()
    {
        return outWarehouseId;
    }

    public void setOutWarehouseId(Long outWarehouseId)
    {
        this.outWarehouseId = outWarehouseId;
    }

    public Long getInWarehouseId()
    {
        return inWarehouseId;
    }

    public void setInWarehouseId(Long inWarehouseId)
    {
        this.inWarehouseId = inWarehouseId;
    }

    public LocalDate getExpectedDate()
    {
        return expectedDate;
    }

    public void setExpectedDate(LocalDate expectedDate)
    {
        this.expectedDate = expectedDate;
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
