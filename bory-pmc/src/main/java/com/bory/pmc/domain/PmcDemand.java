package com.bory.pmc.domain;

import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 需求池主表，对应数据库表 pmc_demand
 * <p>
 * 补的是 MRP 的结构性缺口：现有 MRP 没有需求表，需求输入直接是「未结案工单待领料行」。
 * 需求池把销售订单行 / 项目 / 手工 / 预测统一纳管，再交给 MPS 做产销平衡。
 * 单号 DEM-YYYYMM-XXXXX 由编码中心 PMC_DEMAND 发号。
 * 客户信息不落列：销售来源经 sourceDocId 关联 sales_order 取，列表由 Mapper JOIN 得出。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("pmc_demand")
public class PmcDemand extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 需求单号（DEM-YYYYMM-XXXXX，编码中心 PMC_DEMAND 发号） */
    private String demandNo;

    /** 需求来源：字典 erp_pmc_demand_source（SALES_ORDER/PROJECT/MANUAL/FORECAST） */
    private String sourceType;

    /** 来源单据ID（sales_order.id / pm_project.id；手工与预测为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceDocId;

    /** 来源单据号快照 */
    private String sourceDocNo;

    /** 来源单据日期快照 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate sourceDocDate;

    /** 需求优先级（1-9，1最高） */
    private Integer priority;

    /** 需求交期（明细行最早需求日期，便于列表筛选） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 需求状态：字典 erp_pmc_demand_status（DRAFT/OPEN/PLANNING/PLANNED/CLOSED/CANCELLED） */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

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

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
