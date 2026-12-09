package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 需求池明细行返回体（详情用）
 * <p>
 * 字段与实体一致：物料/单位快照列就是冗余存储（单据留痕），直接透出，不做实时回查——
 * 物料主数据改名不能改写历史需求单口径。已分配量不在本 VO 展开，行是否进计划看 lineStatus。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcDemandLineVO
{
    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 需求单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long demandId;

    /** 行号（10步进） */
    private Integer lineNo;

    /** 来源明细行ID（销售来源=sales_order_line.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceLineId;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 需求数量（基本单位） */
    private BigDecimal demandQty;

    /** 需求交期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 行状态：字典 erp_pmc_demand_line_status（本切片只在新建时写 OPEN） */
    private String lineStatus;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date gmtCreate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDemandId() { return demandId; }
    public void setDemandId(Long demandId) { this.demandId = demandId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getDemandQty() { return demandQty; }
    public void setDemandQty(BigDecimal demandQty) { this.demandQty = demandQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }
}
