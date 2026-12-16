package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * MRP 建议转采购申请入参
 * <p>
 * 一次提交把勾选的多条 OPEN 建议合并成「一张多行」的采购申请草稿（audit_status=0），
 * 由计划员在采购申请页面复核后再走审批与转单，MRP 侧不越权推进采购状态机。
 * lines 只带建议ID与可改数量：物料/单位/需求日期一律取建议行快照，不接受前端改写，
 * 避免建议与申请两套口径对不上。qty 允许大于净缺口（凑最小包装量/起订量），但必须 &gt; 0。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpConvertRequest
{
    /** 申请日期，为空取当天 */
    private LocalDate applyDate;

    /** 期望到货日期，为空取所选建议里最早的需求日期 */
    private LocalDate requiredDate;

    /** 申请备注，为空时按建议号自动汇总 */
    private String remark;

    /** 转单行，至少一行 */
    @Valid
    @NotEmpty(message = "请至少勾选一条采购建议")
    private List<Line> lines;

    public LocalDate getApplyDate() { return applyDate; }
    public void setApplyDate(LocalDate applyDate) { this.applyDate = applyDate; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("applyDate", getApplyDate())
                .append("requiredDate", getRequiredDate())
                .append("remark", getRemark())
                .append("lines", getLines())
                .toString();
    }

    /**
     * 转单行：建议供应商与预计单价只是给采购员的建议值，可留空
     */
    public static class Line
    {
        /** 采购建议ID（mrp_purchase_suggestion.id） */
        @NotNull(message = "采购建议ID不能为空")
        private Long suggestionId;

        /** 申请数量，为空取建议净缺口 */
        @DecimalMin(value = "0.000001", message = "申请数量必须大于 0")
        private BigDecimal qty;

        /** 建议供应商（supplier.id），可空 */
        private Long suggestSupplierId;

        /** 预计含税单价，可空 */
        private BigDecimal estimatedPrice;

        public Long getSuggestionId() { return suggestionId; }
        public void setSuggestionId(Long suggestionId) { this.suggestionId = suggestionId; }

        public BigDecimal getQty() { return qty; }
        public void setQty(BigDecimal qty) { this.qty = qty; }

        public Long getSuggestSupplierId() { return suggestSupplierId; }
        public void setSuggestSupplierId(Long suggestSupplierId) { this.suggestSupplierId = suggestSupplierId; }

        public BigDecimal getEstimatedPrice() { return estimatedPrice; }
        public void setEstimatedPrice(BigDecimal estimatedPrice) { this.estimatedPrice = estimatedPrice; }

        @Override
        public String toString()
        {
            return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                    .append("suggestionId", getSuggestionId())
                    .append("qty", getQty())
                    .append("suggestSupplierId", getSuggestSupplierId())
                    .append("estimatedPrice", getEstimatedPrice())
                    .toString();
        }
    }
}
