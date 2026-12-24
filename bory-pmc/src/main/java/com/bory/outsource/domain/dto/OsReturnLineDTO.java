package com.bory.outsource.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 委外退补料明细行入参。
 * <p>余料退回 / 客供补发必须指定订单用料行（orderMaterialId）；不良退修允许按订单行（orderDetailId）
 * 退成品，此时 orderMaterialId 置空。物料快照优先按用料行/订单行回填，前端传入仅作兜底。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsReturnLineDTO
{
    /** 订单用料行ID：余料退回/客供补发必填，不良退修成品行可空 */
    private Long orderMaterialId;

    /** 订单行ID：不良退修成品行必填；其余可由用料行派生 */
    private Long orderDetailId;

    /** 物料ID：不良退修成品行必填；其余按用料行带出 */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 本厂仓库位ID：余额退回为入库库位，补发/不良退修为出库库位 */
    @NotNull(message = "库位不能为空")
    private Long locationSiteId;

    /** 批次号：余料退回可空（按 FIFO 扣减） */
    private String lotNo;

    /** 数量 */
    @NotNull(message = "数量不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "数量必须大于 0")
    private BigDecimal qty;

    /** 备注 */
    private String remark;

    public Long getOrderMaterialId()
    {
        return orderMaterialId;
    }

    public void setOrderMaterialId(Long orderMaterialId)
    {
        this.orderMaterialId = orderMaterialId;
    }

    public Long getOrderDetailId()
    {
        return orderDetailId;
    }

    public void setOrderDetailId(Long orderDetailId)
    {
        this.orderDetailId = orderDetailId;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getMaterialName()
    {
        return materialName;
    }

    public void setMaterialName(String materialName)
    {
        this.materialName = materialName;
    }

    public String getSpecModel()
    {
        return specModel;
    }

    public void setSpecModel(String specModel)
    {
        this.specModel = specModel;
    }

    public Long getLocationSiteId()
    {
        return locationSiteId;
    }

    public void setLocationSiteId(Long locationSiteId)
    {
        this.locationSiteId = locationSiteId;
    }

    public String getLotNo()
    {
        return lotNo;
    }

    public void setLotNo(String lotNo)
    {
        this.lotNo = lotNo;
    }

    public BigDecimal getQty()
    {
        return qty;
    }

    public void setQty(BigDecimal qty)
    {
        this.qty = qty;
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
