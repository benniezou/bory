package com.bory.mes.production.domain.vo;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * FE-08 覆盖缺口清单（GET /mes/esop/dashboard/coverage，§3.2 分页）。
 * <p>
 * 场景粒度上限：一期取 产品×工序×设备（FE-G78），caliberNote 声明；J02 路线维度不进。
 * 状态判定：COVERED=命中且版本 EFFECTIVE（J06 只看版本状态与生效区间，不看主档）；
 * PARTIAL=场景内规则部分生效；INVALID=有 SOP 但版本失效/区间外；
 * CONFLICT=同一 SOP 多版本同时命中（取 mes_esop_match_item VERSION_CONFLICT 落库行，J07）；
 * NOT_COVERED=正式执行出现过但无生效规则命中（现状报表口径，非"应覆盖清单"缺口——J01 清单无载体）。
 * <b>NOT_APPLICABLE 一期不产出</b>：无正式"不适用"配置依据载体（J08），notApplicableNote 声明。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopCoverageGapVO implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long total;
    private Integer pageNum;
    private Integer pageSize;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime asOfTime;
    /** 场景粒度与分母口径声明（FE-G78/FE-G69） */
    private String caliberNote;
    /** 不产出 NOT_APPLICABLE 的声明（J08） */
    private String notApplicableNote;
    /** 版本状态判定依赖 SOP 端口；缺席时行状态降级说明 */
    private List<String> notes = new ArrayList<>();

    private List<GapRow> rows = new ArrayList<>();

    /** 单场景行 */
    public static class GapRow implements Serializable
    {
        private static final long serialVersionUID = 1L;

        @JsonSerialize(using = ToStringSerializer.class)
        private Long productId;
        private Integer operationSeq;
        private String equipmentCode;
        /** COVERED/PARTIAL/INVALID/CONFLICT/NOT_COVERED（一期无 NOT_APPLICABLE） */
        private String coverageStatus;
        /** 该场景 ACTIVE 且在区间的规则数（分母侧规模） */
        private Long ruleCount;
        /** 版本可判定且当前有效的规则数（J06） */
        private Long effectiveRuleCount;
        /** 场景内出现的 SOP（引用列，跳转 FE-07/规则管理带上下文 BI08） */
        @JsonSerialize(using = ToStringSerializer.class)
        private List<Long> sopIds = new ArrayList<>();
        /** 判定依据摘要（端口缺席/版本悬空等降级说明落此） */
        private String note;

        public Long getProductId() { return productId; }
        public void setProductId(Long productId) { this.productId = productId; }
        public Integer getOperationSeq() { return operationSeq; }
        public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }
        public String getEquipmentCode() { return equipmentCode; }
        public void setEquipmentCode(String equipmentCode) { this.equipmentCode = equipmentCode; }
        public String getCoverageStatus() { return coverageStatus; }
        public void setCoverageStatus(String coverageStatus) { this.coverageStatus = coverageStatus; }
        public Long getRuleCount() { return ruleCount; }
        public void setRuleCount(Long ruleCount) { this.ruleCount = ruleCount; }
        public Long getEffectiveRuleCount() { return effectiveRuleCount; }
        public void setEffectiveRuleCount(Long effectiveRuleCount) { this.effectiveRuleCount = effectiveRuleCount; }
        public List<Long> getSopIds() { return sopIds; }
        public void setSopIds(List<Long> sopIds) { this.sopIds = sopIds; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
    }

    public Long getTotal() { return total; }
    public void setTotal(Long total) { this.total = total; }

    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public LocalDateTime getAsOfTime() { return asOfTime; }
    public void setAsOfTime(LocalDateTime asOfTime) { this.asOfTime = asOfTime; }

    public String getCaliberNote() { return caliberNote; }
    public void setCaliberNote(String caliberNote) { this.caliberNote = caliberNote; }

    public String getNotApplicableNote() { return notApplicableNote; }
    public void setNotApplicableNote(String notApplicableNote) { this.notApplicableNote = notApplicableNote; }

    public List<String> getNotes() { return notes; }
    public void setNotes(List<String> notes) { this.notes = notes; }

    public List<GapRow> getRows() { return rows; }
    public void setRows(List<GapRow> rows) { this.rows = rows; }
}
