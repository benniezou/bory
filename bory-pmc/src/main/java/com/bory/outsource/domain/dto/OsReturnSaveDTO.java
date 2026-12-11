package com.bory.outsource.domain.dto;

import com.bory.outsource.domain.dto.OsReturnLineDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.LocalDate;
import java.util.List;

/**
 * 委外退补料单草稿保存入参：主档 + 明细行。
 * <p>returnNo/returnStatus/supplierId 由服务端生成或从订单带出；warehouseId 为空时按类型默认
 * （余料退回取订单收货仓，补发/不良退修取最近已确认发料单发料仓）。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsReturnSaveDTO
{
    /** 退补料单ID：空为新建，非空为修改草稿 */
    private Long id;

    /** 委外订单ID */
    private Long orderId;

    /** 单据类型：REMAIN_RETURN / DEFECT_RETURN / REPLENISH_ISSUE */
    @NotBlank(message = "单据类型不能为空")
    private String returnType;

    /** 退补料日期，空默认今天 */
    private LocalDate returnDate;

    /** 本厂仓ID：余料退回为入库仓，补发/不良退修为出库仓 */
    private Long warehouseId;

    /** 外协仓ID：余料退回/客供补发必填，不良退修可空 */
    private Long outsideWarehouseId;

    /** 备注 */
    private String remark;

    /** 明细行 */
    @NotEmpty(message = "退补料单明细不能为空")
    private List<@Valid OsReturnLineDTO> lines;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public String getReturnType()
    {
        return returnType;
    }

    public void setReturnType(String returnType)
    {
        this.returnType = returnType;
    }

    public LocalDate getReturnDate()
    {
        return returnDate;
    }

    public void setReturnDate(LocalDate returnDate)
    {
        this.returnDate = returnDate;
    }

    public Long getWarehouseId()
    {
        return warehouseId;
    }

    public void setWarehouseId(Long warehouseId)
    {
        this.warehouseId = warehouseId;
    }

    public Long getOutsideWarehouseId()
    {
        return outsideWarehouseId;
    }

    public void setOutsideWarehouseId(Long outsideWarehouseId)
    {
        this.outsideWarehouseId = outsideWarehouseId;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public List<OsReturnLineDTO> getLines()
    {
        return lines;
    }

    public void setLines(List<OsReturnLineDTO> lines)
    {
        this.lines = lines;
    }
}
