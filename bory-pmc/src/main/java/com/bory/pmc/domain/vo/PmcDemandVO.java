package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 需求池列表/详情返回体
 * <p>
 * lineCount / totalQty 是实体上没有的派生字段：列表页要对单据做「多不多、大不大」的
 * 第一屏判断，逐单查明细是 N+1，因此由一次 GROUP BY 聚合成 map 后回填（无明细补 0）。
 * 已排产量刻意不在这里展开——它 = SUM(pmc_mps_demand_rel.allocated_qty)，属 MPS 侧口径，
 * 本切片只保证 lineStatus 可见（由分配服务单点维护）。
 * lines 仅详情接口填充，列表接口为空。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcDemandVO
{
    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 需求单号（DEM-YYYYMM-XXXXX） */
    private String demandNo;

    /** 需求来源：字典 erp_pmc_demand_source */
    private String sourceType;

    /** 来源单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceDocId;

    /** 来源单据号快照 */
    private String sourceDocNo;

    /** 来源单据日期快照 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate sourceDocDate;

    /** 需求优先级（1-9，1最高） */
    private Integer priority;

    /** 需求交期（= 明细行最早需求日期，服务端计算） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 需求状态：字典 erp_pmc_demand_status */
    private String status;

    /** 备注 */
    private String remark;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date gmtCreate;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date gmtModified;

    /** 明细行数（派生，列表回填） */
    private Integer lineCount;

    /** 需求数量合计（派生，基本单位，列表回填） */
    private BigDecimal totalQty;

    /** 明细行（仅详情返回） */
    private List<PmcDemandLineVO> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDemandNo() { return demandNo; }
    public void setDemandNo(String demandNo) { this.demandNo = demandNo; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public LocalDate getSourceDocDate() { return sourceDocDate; }
    public void setSourceDocDate(LocalDate sourceDocDate) { this.sourceDocDate = sourceDocDate; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public Date getGmtModified() { return gmtModified; }
    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }

    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }

    public BigDecimal getTotalQty() { return totalQty; }
    public void setTotalQty(BigDecimal totalQty) { this.totalQty = totalQty; }

    public List<PmcDemandLineVO> getLines() { return lines; }
    public void setLines(List<PmcDemandLineVO> lines) { this.lines = lines; }

    /**
     * 销售订单导入结果计数。
     * <p>
     * skippedLineCount 只统计「同一 source_line_id 已在未删除需求明细里」的去重跳过；
     * 查不到的行（订单已关闭/已删/无待交付量）直接报错，不混进跳过数，
     * 否则计划员会把「取数失败」误读成「已导入」。
     * </p>
     */
    public static class ImportResult
    {
        /** 新增需求单数（一张销售订单一单） */
        private int docCount;

        /** 新增明细行数 */
        private int lineCount;

        /** 因重复导入被跳过的行数 */
        private int skippedLineCount;

        public int getDocCount() { return docCount; }
        public void setDocCount(int docCount) { this.docCount = docCount; }

        public int getLineCount() { return lineCount; }
        public void setLineCount(int lineCount) { this.lineCount = lineCount; }

        public int getSkippedLineCount() { return skippedLineCount; }
        public void setSkippedLineCount(int skippedLineCount) { this.skippedLineCount = skippedLineCount; }
    }
}
