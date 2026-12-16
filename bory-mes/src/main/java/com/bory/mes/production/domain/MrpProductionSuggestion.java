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
 * MRP 生产建议，对应数据库表 mrp_production_suggestion
 * <p>
 * 制造件（BUY/MAKE 判定为 MAKE，且命中默认已发布 BOM）净需求大于 0 时产出，
 * 与采购建议同批次落库；parent_suggestion_id 串起 BOM 父子链路，
 * 下推时按 bom_level 由父到子建工单，子工单挂到父工单下。
 * 建议数量 = 净需求，需求日期继承需求快照行；提前期物料主档未维护，暂按 1 天。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@TableName("mrp_production_suggestion")
public class MrpProductionSuggestion extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 建议号（MPS-YYYYMM-XXXXX，编码中心 MRP_PRODUCTION_SUGGESTION 发号） */
    private String suggestionNo;

    /** 来源MRP运算批次ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planRunId;

    /** 来源需求快照行ID（mrp_requirement.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long requirementId;

    /** 父建议ID（BOM 父子链路，顶层为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentSuggestionId;

    /** BOM 层级（顶层=0） */
    private Integer bomLevel;

    /** 来源根工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long rootMoId;

    /** 来源根工单号 */
    private String rootMoNo;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 基本单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 毛需求 */
    private BigDecimal grossReqQty;

    /** 净需求 */
    private BigDecimal netQty;

    /** 建议生产数量（=净需求） */
    private BigDecimal suggestedQty;

    /** 需求日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate requiredDate;

    /** 提前期天数（物料未维护时默认 1） */
    private Integer leadTimeDays;

    /** 建议生产车间ID（继承来源工单） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workshopSiteId;

    /** 建议生产车间名称 */
    private String workshopSiteName;

    /** 状态：OPEN / CONVERTED / IGNORED（字典 erp_mrp_status） */
    private String status;

    /** 已下推工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 已下推工单号 */
    private String productionOrderNo;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSuggestionNo() { return suggestionNo; }
    public void setSuggestionNo(String suggestionNo) { this.suggestionNo = suggestionNo; }

    public Long getPlanRunId() { return planRunId; }
    public void setPlanRunId(Long planRunId) { this.planRunId = planRunId; }

    public Long getRequirementId() { return requirementId; }
    public void setRequirementId(Long requirementId) { this.requirementId = requirementId; }

    public Long getParentSuggestionId() { return parentSuggestionId; }
    public void setParentSuggestionId(Long parentSuggestionId) { this.parentSuggestionId = parentSuggestionId; }

    public Integer getBomLevel() { return bomLevel; }
    public void setBomLevel(Integer bomLevel) { this.bomLevel = bomLevel; }

    public Long getRootMoId() { return rootMoId; }
    public void setRootMoId(Long rootMoId) { this.rootMoId = rootMoId; }

    public String getRootMoNo() { return rootMoNo; }
    public void setRootMoNo(String rootMoNo) { this.rootMoNo = rootMoNo; }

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

    public BigDecimal getNetQty() { return netQty; }
    public void setNetQty(BigDecimal netQty) { this.netQty = netQty; }

    public BigDecimal getSuggestedQty() { return suggestedQty; }
    public void setSuggestedQty(BigDecimal suggestedQty) { this.suggestedQty = suggestedQty; }

    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }

    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }

    public Long getWorkshopSiteId() { return workshopSiteId; }
    public void setWorkshopSiteId(Long workshopSiteId) { this.workshopSiteId = workshopSiteId; }

    public String getWorkshopSiteName() { return workshopSiteName; }
    public void setWorkshopSiteName(String workshopSiteName) { this.workshopSiteName = workshopSiteName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long productionOrderId) { this.productionOrderId = productionOrderId; }

    public String getProductionOrderNo() { return productionOrderNo; }
    public void setProductionOrderNo(String productionOrderNo) { this.productionOrderNo = productionOrderNo; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
