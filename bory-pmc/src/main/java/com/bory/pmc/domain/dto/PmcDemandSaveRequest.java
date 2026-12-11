package com.bory.pmc.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 需求池单据头 + 明细行保存入参（新建/修改共用）
 * <p>
 * 入参刻意不收的东西：
 * demandNo（编码中心发号）、头 requiredDate（= 行最早需求日期，服务端算，防前端传错口径）、
 * 行 lineNo（服务端按 10 步进重排，前端传了也不信）、物料快照列（按 materialId 回查主数据回填）。
 * SALES_ORDER 来源不走本入参建行，其行由导入接口按销售订单二次取数生成。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcDemandSaveRequest
{
    /** 主键ID（修改必填，新建为空） */
    private Long id;

    /** 需求来源：PROJECT/MANUAL/FORECAST（SALES_ORDER 走导入接口） */
    private String sourceType;

    /** 来源单据ID（PROJECT=pm_project.id；MANUAL/FORECAST 为空） */
    private Long sourceDocId;

    /** 需求优先级（1-9，1最高；空默认 5） */
    @Min(value = 1, message = "需求优先级必须在 1-9 之间（1 最高）")
    @Max(value = 9, message = "需求优先级必须在 1-9 之间（1 最高）")
    private Integer priority;

    /** 单据备注 */
    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    /** 明细行 */
    private List<Line> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    /** 明细行入参：只收计划员真正录入的字段，快照列由服务端回填 */
    public static class Line
    {
        /** 物料ID（必填，须存在于物料主数据） */
        private Long materialId;

        /** 需求数量（基本单位，&gt; 0） */
        private BigDecimal demandQty;

        /** 需求交期 */
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate requiredDate;

        /** 行备注 */
        private String remark;

        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }

        public BigDecimal getDemandQty() { return demandQty; }
        public void setDemandQty(BigDecimal demandQty) { this.demandQty = demandQty; }

        public LocalDate getRequiredDate() { return requiredDate; }
        public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }

    /**
     * 销售订单导入入参。
     * <p>
     * 只收 lineIds：数量（净待交付量）、物料快照、交期一律落库前经
     * PmcDemandSourceMapper.selectSalesOrderLinesByIds 二次取数，前端传什么都不信。
     * priority 为空时取默认优先级 5（导入是批量动作，通常不需要逐单调权）。
     * </p>
     */
    public static class ImportRequest
    {
        /** 勾选的销售订单行ID */
        @NotEmpty(message = "请选择要导入的销售订单行")
        private List<Long> lineIds;

        /** 统一优先级（1-9，可空默认 5） */
        @Min(value = 1, message = "需求优先级必须在 1-9 之间（1 最高）")
        @Max(value = 9, message = "需求优先级必须在 1-9 之间（1 最高）")
        private Integer priority;

        /** 单据备注（写入每张生成的需求单） */
        @Size(max = 500, message = "备注不能超过 500 个字符")
        private String remark;

        public List<Long> getLineIds() { return lineIds; }
        public void setLineIds(List<Long> lineIds) { this.lineIds = lineIds; }

        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }

        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }
}
