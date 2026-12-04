package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 委外发料单行入参：指定订单用料行与出库维度。
 * <p>物料快照由服务端按用料行回填，前端只提交 orderMaterialId 与出库库位/批次。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsIssueLineDTO
{
    /** 行号：空按提交顺序生成 */
    private Integer lineNo;

    /** 订单用料行ID（os_order_material.id，须为本厂供料） */
    private Long orderMaterialId;

    /** 出库库区 site.id（usage=ZONE） */
    private Long zoneSiteId;

    /** 出库库位 site.id（usage=BIN） */
    private Long locationSiteId;

    /** 批次号，空表示无批次 */
    private String lotNo;

    /** 发料数量（基本单位，必须大于 0） */
    private BigDecimal qty;

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public Long getOrderMaterialId()
    {
        return orderMaterialId;
    }

    public void setOrderMaterialId(Long orderMaterialId)
    {
        this.orderMaterialId = orderMaterialId;
    }

    public Long getZoneSiteId()
    {
        return zoneSiteId;
    }

    public void setZoneSiteId(Long zoneSiteId)
    {
        this.zoneSiteId = zoneSiteId;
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
}
