package com.bory.mes.production.domain.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * MRP 生产建议下推建单入参
 * <p>
 * 勾选的多条 OPEN 建议按「物料 + BOM 层级 + 需求周桶 + 父工单」合单，
 * 每组生成一张草稿工单；autoRelease=true 时逐张走正式下达（FIFO 锁料）。
 * 计划开工日默认取需求日期减建议提前期，可用 planStartDate 统一覆盖（排产平移）。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
public class MrpPushRequest
{
    /** 生产建议ID列表，至少一条，重复 ID 自动去重 */
    @NotEmpty(message = "请至少选择一条生产建议")
    private List<Long> suggestionIds;

    /** 是否建单后立即下达（默认 false，只建草稿，由计划员复核） */
    private Boolean autoRelease;

    /** 统一计划开工日，为空按需求日期 − 提前期逐单推算 */
    private LocalDate planStartDate;

    /** 建单备注，为空按建议号自动汇总 */
    private String remark;

    public List<Long> getSuggestionIds() { return suggestionIds; }
    public void setSuggestionIds(List<Long> suggestionIds) { this.suggestionIds = suggestionIds; }

    public Boolean getAutoRelease() { return autoRelease; }
    public void setAutoRelease(Boolean autoRelease) { this.autoRelease = autoRelease; }

    public LocalDate getPlanStartDate() { return planStartDate; }
    public void setPlanStartDate(LocalDate planStartDate) { this.planStartDate = planStartDate; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("suggestionIds", getSuggestionIds())
                .append("autoRelease", getAutoRelease())
                .append("planStartDate", getPlanStartDate())
                .append("remark", getRemark())
                .toString();
    }
}
