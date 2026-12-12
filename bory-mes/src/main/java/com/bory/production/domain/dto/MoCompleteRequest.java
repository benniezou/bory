package com.bory.production.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 工单完工入库入参
 * <p>
 * 后端生成一张 inv_receipt（receipt_type=PRODUCTION）并走「提交 → 审核 → 过账」三连，
 * 过账成功后回写工单 completed_qty / scrap_qty 与状态（COMPLETED / PARTIAL_COMPLETED）。
 * 入库仓库/库区/库位为空时取工单主档的默认目标库；三者必须属于同一层级链，
 * 由库存入库校验兜底。批次管控产品必须给 lotNo（不传时按工单号建议）。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class MoCompleteRequest
{
    /** 工单ID */
    @NotNull(message = "生产工单ID不能为空")
    private Long moId;

    /** 客户端请求号：非空时作为完工幂等键，超时重试返回首次入库结果 */
    private String requestId;

    /** 本次入库合格数量，为空表示剩余计划数量全部完工 */
    private BigDecimal qualifiedQty;

    /** 本次报废数量，为空取 0（报废只计数，不入库） */
    private BigDecimal scrapQty;

    /** 入库仓库（site.id），为空取工单默认仓库 */
    private Long warehouseSiteId;

    /** 入库库区（site.id），为空取工单默认库区 */
    private Long zoneSiteId;

    /** 入库库位（site.id），为空取工单默认库位 */
    private Long locationSiteId;

    /** 批次号，产品启用批次管理时必填 */
    private String lotNo;

    /** 生产日期，为空取当天 */
    private LocalDate productionDate;

    /** 备注，为空时按工单号自动生成 */
    private String remark;

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }

    public BigDecimal getScrapQty() { return scrapQty; }
    public void setScrapQty(BigDecimal scrapQty) { this.scrapQty = scrapQty; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public LocalDate getProductionDate() { return productionDate; }
    public void setProductionDate(LocalDate productionDate) { this.productionDate = productionDate; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("moId", getMoId())
                .append("qualifiedQty", getQualifiedQty())
                .append("scrapQty", getScrapQty())
                .append("warehouseSiteId", getWarehouseSiteId())
                .append("zoneSiteId", getZoneSiteId())
                .append("locationSiteId", getLocationSiteId())
                .append("lotNo", getLotNo())
                .append("productionDate", getProductionDate())
                .append("remark", getRemark())
                .toString();
    }
}
