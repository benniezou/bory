package com.bory.outsource.domain.dto;

import com.bory.outsource.domain.dto.OsOrderDetailSaveDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 委外订单草稿保存入参：订单头 + 明细（含工序/用料/模具三层子行）。
 * <p>orderNo/orderStatus 由服务端生成或推进，前端传入一律忽略。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderSaveDTO
{
    /** 订单ID：空为新建，非空为修改草稿 */
    private Long id;

    /** 供应商ID */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 来源类型：PRODUCTION_ORDER/MRP_SUGGESTION/MANUAL，空默认 MANUAL */
    private String sourceType;

    /** 来源单号快照 */
    private String sourceRefNo;

    /** 订单类型：PROCESS/PRODUCT/MIXED，空默认 PROCESS */
    private String orderType;

    /** 外协仓 site.id（须为供应商已启用映射） */
    @NotNull(message = "外协仓不能为空")
    private Long outWarehouseId;

    /** 收货仓 site.id（primaryUsage=WAREHOUSE） */
    @NotNull(message = "收货仓不能为空")
    private Long inWarehouseId;

    /** 订单日期，空默认今天 */
    private LocalDate orderDate;

    /** 期望交付日期 */
    private LocalDate expectedDate;

    /** 币种，空默认 CNY */
    private String currencyCode;

    /** 订单税率，空默认 0.13 */
    @DecimalMin(value = "0", message = "税率不能为负")
    private BigDecimal taxRate;

    /** 备注 */
    private String remark;

    /** 明细行 */
    @NotEmpty(message = "订单明细不能为空")
    private List<@Valid OsOrderDetailSaveDTO> details;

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

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public String getSourceRefNo()
    {
        return sourceRefNo;
    }

    public void setSourceRefNo(String sourceRefNo)
    {
        this.sourceRefNo = sourceRefNo;
    }

    public String getOrderType()
    {
        return orderType;
    }

    public void setOrderType(String orderType)
    {
        this.orderType = orderType;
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

    public LocalDate getOrderDate()
    {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate)
    {
        this.orderDate = orderDate;
    }

    public LocalDate getExpectedDate()
    {
        return expectedDate;
    }

    public void setExpectedDate(LocalDate expectedDate)
    {
        this.expectedDate = expectedDate;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public BigDecimal getTaxRate()
    {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate)
    {
        this.taxRate = taxRate;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public List<OsOrderDetailSaveDTO> getDetails()
    {
        return details;
    }

    public void setDetails(List<OsOrderDetailSaveDTO> details)
    {
        this.details = details;
    }
}
