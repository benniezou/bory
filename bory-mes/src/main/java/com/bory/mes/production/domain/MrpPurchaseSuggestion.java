package com.bory.mes.production.domain;

import java.math.BigDecimal;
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
 * MRP 采购建议，对应数据库表 mrp_purchase_suggestion
 * <p>
 * 建议号 MRP-YYYYMM-XXXXX 由编码中心 MRP_SUGGESTION 发号。全量运算口径：
 * 毛需求 = 未结案工单用料行的（需求 − 已领 + 已退）汇总；可用 = 库存可用量 + 工单有效预占量
 * + 同物料已占用建议量（OPEN 或已转未删申请）；净缺口 > 0 才落建议，避免重复建单。
 * 转采购落点为采购申请单（PR）而不是采购订单：PO 的唯一来源是「已审批申请转单」，
 * 转成后 status=CONVERTED 并回写 requisition_id / requisition_no，单向关联不做反向解除
 * （申请被删后下一轮运算会重新补出缺口建议）。
 * plan_run_id 记录建议诞生的运算批次，不随后续重跑变化；历史建议该列为空。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("mrp_purchase_suggestion")
public class MrpPurchaseSuggestion extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 建议单号（MRP-YYYYMM-XXXXX，编码中心 MRP_SUGGESTION 发号） */
    private String suggestionNo;

    /** 来源工单ID（全量 MRP 汇总建议时可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceMoId;

    /** 来源工单号快照 */
    private String sourceMoNo;

    /** 来源运算批次ID（mrp_plan_run.id，P4a 起回填，历史行为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planRunId;

    /** 缺料物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位ID（sys_dict_data.dict_code） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 毛需求数量 */
    private BigDecimal grossReqQty;

    /** 运算时的可用库存数量 */
    private BigDecimal availableStockQty;

    /** 净缺口数量（建议采购量） */
    private BigDecimal shortageQty;

    /** 需求日期（取最早工单的计划完工日） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 建议状态：字典 erp_mrp_status（OPEN/CONVERTED/IGNORED） */
    private String status;

    /** 转生成的采购申请ID（purchase_requisition.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long requisitionId;

    /** 转生成的采购申请单号（PR-YYYYMM-XXXXX） */
    private String requisitionNo;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSuggestionNo() { return suggestionNo; }
    public void setSuggestionNo(String suggestionNo) { this.suggestionNo = suggestionNo; }

    public Long getSourceMoId() { return sourceMoId; }
    public void setSourceMoId(Long sourceMoId) { this.sourceMoId = sourceMoId; }

    public String getSourceMoNo() { return sourceMoNo; }
    public void setSourceMoNo(String sourceMoNo) { this.sourceMoNo = sourceMoNo; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getGrossReqQty() { return grossReqQty; }
    public void setGrossReqQty(BigDecimal grossReqQty) { this.grossReqQty = grossReqQty; }

    public BigDecimal getAvailableStockQty() { return availableStockQty; }
    public void setAvailableStockQty(BigDecimal availableStockQty) { this.availableStockQty = availableStockQty; }

    public BigDecimal getShortageQty() { return shortageQty; }
    public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getRequisitionId() { return requisitionId; }
    public void setRequisitionId(Long requisitionId) { this.requisitionId = requisitionId; }

    public String getRequisitionNo() { return requisitionNo; }
    public void setRequisitionNo(String requisitionNo) { this.requisitionNo = requisitionNo; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
