package com.bory.production.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 生产领料入参
 * <p>
 * 后端按行的发料仓库分组，每个仓库生成一张 inv_issue（issue_type=PRODUCTION_PICK）并立即过账，
 * 过账时携带预占ID，由库存引擎按「仓库+库区+库位+批次+库存状态」完全一致的前提核销预占。
 * lines 为空表示「按未领量整单领料」，此时库区/库位/批次由后端在该行已有预占中按 FIFO 自动挑选；
 * 指定 lines 时只领这些行，数量不得超过未领量（需求 − 已领 + 已退）。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class MoPickRequest
{
    /** 工单ID */
    @NotNull(message = "生产工单ID不能为空")
    private Long moId;

    /** 客户端请求号：非空时作为领料幂等键，超时重试返回首次领料结果 */
    private String requestId;

    /** 领料日期，为空取当天 */
    private LocalDate pickDate;

    /** 备注，为空时按工单号自动生成 */
    private String remark;

    /** 指定领料行；为空则整单按未领量领料 */
    @Valid
    private List<Line> lines;

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public LocalDate getPickDate() { return pickDate; }
    public void setPickDate(LocalDate pickDate) { this.pickDate = pickDate; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("moId", getMoId())
                .append("requestId", getRequestId())
                .append("pickDate", getPickDate())
                .append("remark", getRemark())
                .append("lines", getLines())
                .toString();
    }

    /**
     * 领料行：库区/库位/批次为空时由后端按该工单该行的有效预占回填
     */
    public static class Line
    {
        /** 工单用料行ID（production_order_material.id） */
        @NotNull(message = "领料明细ID不能为空")
        private Long lineId;

        /** 本次领料数量（基本单位） */
        @NotNull(message = "领料数量不能为空")
        @DecimalMin(value = "0.000001", message = "领料数量必须大于 0")
        private BigDecimal qty;

        /** 发料库区（site.id） */
        private Long zoneSiteId;

        /** 发料库位（site.id） */
        private Long locationSiteId;

        /** 批次号，批次管控物料必填 */
        private String lotNo;

        public Long getLineId() { return lineId; }
        public void setLineId(Long lineId) { this.lineId = lineId; }

        public BigDecimal getQty() { return qty; }
        public void setQty(BigDecimal qty) { this.qty = qty; }

        public Long getZoneSiteId() { return zoneSiteId; }
        public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

        public Long getLocationSiteId() { return locationSiteId; }
        public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

        public String getLotNo() { return lotNo; }
        public void setLotNo(String lotNo) { this.lotNo = lotNo; }

        @Override
        public String toString()
        {
            return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                    .append("lineId", getLineId())
                    .append("qty", getQty())
                    .append("zoneSiteId", getZoneSiteId())
                    .append("locationSiteId", getLocationSiteId())
                    .append("lotNo", getLotNo())
                    .toString();
        }
    }
}
