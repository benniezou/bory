package com.bory.mes.production.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产工单主档，对应数据库表 production_order
 * <p>
 * 工单号 MO-YYYYMM-XXXXX 由编码中心 PRODUCTION_ORDER 发号；产品与车间/仓库均落快照列，
 * 避免主档改名后台账对不上。数量三列（plan/completed/scrap）只在下达、领料、报工、完工
 * 四个入口由 Service 回写，页面不可直改；齐套状态 material_reserve_status 描述用料行
 * 预占汇总（UNRESERVED/PARTIAL/RESERVED/RELEASED）。
 * 领料与完工入库不在本表建单据列，统一通过 inv_issue / inv_receipt 的
 * source_doc_type='PRODUCTION_ORDER' + source_doc_no=mo_no 追溯。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("production_order")
public class ProductionOrder extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 生产工单号（MO-YYYYMM-XXXXX，编码中心 PRODUCTION_ORDER 发号） */
    private String moNo;

    /** 工单类型：字典 erp_mo_type（STANDARD/REWORK/TRIAL） */
    private String moType;

    /** 来源类型：字典 erp_mo_source_type（SALES_ORDER/MRP_PLAN/MANUAL） */
    private String sourceType;

    /** 来源销售订单ID（customer 侧，可空，仅做追溯不建外键） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceOrderId;

    /** 来源销售订单号快照 */
    private String sourceOrderNo;

    /** 来源销售订单行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceLineId;

    /** 来源 MRP 运算批次号快照（MRP 下推建单时回填，手工建单为空） */
    private String mrpBatchNo;

    /** 来源 MRP 生产建议ID（mrp_production_suggestion.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mrpSuggestionId;

    /** 关联项目ID（pm_project.id），NULL=未关联；下沉方案 A，变更走留痕端点，项目归档后保留原值禁置空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 建单携带 ON_HOLD 例外授权审批单号（非落库列，仅 createMo 入参承载，留痕表落 approval_no） */
    @TableField(exist = false)
    private String projectApprovalNo;

    /** 产出物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "产出物料不能为空")
    private Long productId;

    /** 产出物料编码快照 */
    private String productCode;

    /** 产出物料名称快照 */
    private String productName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本单位ID（sys_dict_data.dict_code） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 展开用料所使用的 BOM 版本ID（material_bom.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomId;

    /** BOM 版本号快照 */
    private String bomVersion;

    /** 父工单ID（MRP 下推按 BOM 层级建单时串树，顶层为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentOrderId;

    /** 父工单号快照 */
    private String parentOrderNo;

    /** BOM 层级（顶层=0，子件逐层+1） */
    private Integer bomLevel;

    /** 是否被计划冻结期锁定（1 锁定，联动重算不改期不删单） */
    private Integer timeFenceLocked;

    /** 生产车间地点ID（site.id，usage=AREA/PLANT 层级） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workshopSiteId;

    /** 生产车间编码快照 */
    private String workshopSiteCode;

    /** 生产车间名称快照 */
    private String workshopSiteName;

    /** 完工入库仓库地点ID（site.id，usage=WAREHOUSE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long targetWarehouseSiteId;

    /** 完工入库仓库名称快照 */
    private String targetWarehouseName;

    /** 完工入库库区地点ID（site.id，usage=ZONE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long targetZoneSiteId;

    /** 完工入库库位地点ID（site.id，usage=BIN） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long targetLocationSiteId;

    /** 完工入库库位编码快照 */
    private String targetLocationCode;

    /** 计划数量（>0） */
    @NotNull(message = "计划数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "计划数量必须大于 0")
    private BigDecimal planQty;

    /** 累计完工合格数量 */
    private BigDecimal completedQty;

    /** 累计报废数量 */
    private BigDecimal scrapQty;

    /** 计划开工日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planStartDate;

    /** 计划完工日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planEndDate;

    /** 实际开工时间（首次领料时回填） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualStartTime;

    /** 实际完工时间（完工入库时回填） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualEndTime;

    /** 工单状态：字典 erp_mo_status（DRAFT/RELEASED/IN_PROGRESS/PARTIAL_COMPLETED/PAUSED/COMPLETED/CLOSED/CANCELLED） */
    private String moStatus;

    /** 用料齐套状态：字典 erp_mo_reserve_status（UNRESERVED/PARTIAL/RESERVED/RELEASED） */
    private String materialReserveStatus;

    /** 齐套缺口行数（下达锁料后回写，0 表示齐套） */
    private Integer kittingShortageCount;

    /** 齐套时间（首次全料预占成功时回填） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime kittingReleasedTime;

    /** 优先级（1 最高 ~ 9 最低，默认 5） */
    private Integer priority;

    /** 作废原因 */
    private String voidReason;

    /** 作废时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime voidTime;

    /** 作废人 */
    private String voidBy;

    /** 乐观锁版本号（每次状态流转 +1） */
    private Integer version;

    /** 最近一次状态流转幂等键（同键重复提交直接返回原结果） */
    private String lastIdempotencyKey;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 用料明细行（非数据库字段） */
    @TableField(exist = false)
    private List<ProductionOrderMaterial> materials;

    /** 工序报工记录（非数据库字段，仅详情返回） */
    @TableField(exist = false)
    private List<ProductionWorkReport> reports;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMoNo() { return moNo; }
    public void setMoNo(String moNo) { this.moNo = moNo; }

    public String getMoType() { return moType; }
    public void setMoType(String moType) { this.moType = moType; }

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public Long getSourceOrderId() { return sourceOrderId; }
    public void setSourceOrderId(Long sourceOrderId) { this.sourceOrderId = sourceOrderId; }

    public String getSourceOrderNo() { return sourceOrderNo; }
    public void setSourceOrderNo(String sourceOrderNo) { this.sourceOrderNo = sourceOrderNo; }

    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }

    public String getMrpBatchNo() { return mrpBatchNo; }
    public void setMrpBatchNo(String mrpBatchNo) { this.mrpBatchNo = mrpBatchNo; }

    public Long getMrpSuggestionId() { return mrpSuggestionId; }
    public void setMrpSuggestionId(Long mrpSuggestionId) { this.mrpSuggestionId = mrpSuggestionId; }

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }

    public String getProjectApprovalNo() { return projectApprovalNo; }
    public void setProjectApprovalNo(String projectApprovalNo) { this.projectApprovalNo = projectApprovalNo; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public String getBomVersion() { return bomVersion; }
    public void setBomVersion(String bomVersion) { this.bomVersion = bomVersion; }

    public Long getParentOrderId() { return parentOrderId; }
    public void setParentOrderId(Long parentOrderId) { this.parentOrderId = parentOrderId; }

    public String getParentOrderNo() { return parentOrderNo; }
    public void setParentOrderNo(String parentOrderNo) { this.parentOrderNo = parentOrderNo; }

    public Integer getBomLevel() { return bomLevel; }
    public void setBomLevel(Integer bomLevel) { this.bomLevel = bomLevel; }

    public Integer getTimeFenceLocked() { return timeFenceLocked; }
    public void setTimeFenceLocked(Integer timeFenceLocked) { this.timeFenceLocked = timeFenceLocked; }

    public Long getWorkshopSiteId() { return workshopSiteId; }
    public void setWorkshopSiteId(Long workshopSiteId) { this.workshopSiteId = workshopSiteId; }

    public String getWorkshopSiteCode() { return workshopSiteCode; }
    public void setWorkshopSiteCode(String workshopSiteCode) { this.workshopSiteCode = workshopSiteCode; }

    public String getWorkshopSiteName() { return workshopSiteName; }
    public void setWorkshopSiteName(String workshopSiteName) { this.workshopSiteName = workshopSiteName; }

    public Long getTargetWarehouseSiteId() { return targetWarehouseSiteId; }
    public void setTargetWarehouseSiteId(Long targetWarehouseSiteId) { this.targetWarehouseSiteId = targetWarehouseSiteId; }

    public String getTargetWarehouseName() { return targetWarehouseName; }
    public void setTargetWarehouseName(String targetWarehouseName) { this.targetWarehouseName = targetWarehouseName; }

    public Long getTargetZoneSiteId() { return targetZoneSiteId; }
    public void setTargetZoneSiteId(Long targetZoneSiteId) { this.targetZoneSiteId = targetZoneSiteId; }

    public Long getTargetLocationSiteId() { return targetLocationSiteId; }
    public void setTargetLocationSiteId(Long targetLocationSiteId) { this.targetLocationSiteId = targetLocationSiteId; }

    public String getTargetLocationCode() { return targetLocationCode; }
    public void setTargetLocationCode(String targetLocationCode) { this.targetLocationCode = targetLocationCode; }

    public BigDecimal getPlanQty() { return planQty; }
    public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

    public BigDecimal getCompletedQty() { return completedQty; }
    public void setCompletedQty(BigDecimal completedQty) { this.completedQty = completedQty; }

    public BigDecimal getScrapQty() { return scrapQty; }
    public void setScrapQty(BigDecimal scrapQty) { this.scrapQty = scrapQty; }

    public LocalDate getPlanStartDate() { return planStartDate; }
    public void setPlanStartDate(LocalDate planStartDate) { this.planStartDate = planStartDate; }

    public LocalDate getPlanEndDate() { return planEndDate; }
    public void setPlanEndDate(LocalDate planEndDate) { this.planEndDate = planEndDate; }

    public LocalDateTime getActualStartTime() { return actualStartTime; }
    public void setActualStartTime(LocalDateTime actualStartTime) { this.actualStartTime = actualStartTime; }

    public LocalDateTime getActualEndTime() { return actualEndTime; }
    public void setActualEndTime(LocalDateTime actualEndTime) { this.actualEndTime = actualEndTime; }

    public String getMoStatus() { return moStatus; }
    public void setMoStatus(String moStatus) { this.moStatus = moStatus; }

    public String getMaterialReserveStatus() { return materialReserveStatus; }
    public void setMaterialReserveStatus(String materialReserveStatus) { this.materialReserveStatus = materialReserveStatus; }

    public Integer getKittingShortageCount() { return kittingShortageCount; }
    public void setKittingShortageCount(Integer kittingShortageCount) { this.kittingShortageCount = kittingShortageCount; }

    public LocalDateTime getKittingReleasedTime() { return kittingReleasedTime; }
    public void setKittingReleasedTime(LocalDateTime kittingReleasedTime) { this.kittingReleasedTime = kittingReleasedTime; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }

    public LocalDateTime getVoidTime() { return voidTime; }
    public void setVoidTime(LocalDateTime voidTime) { this.voidTime = voidTime; }

    public String getVoidBy() { return voidBy; }
    public void setVoidBy(String voidBy) { this.voidBy = voidBy; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public String getLastIdempotencyKey() { return lastIdempotencyKey; }
    public void setLastIdempotencyKey(String lastIdempotencyKey) { this.lastIdempotencyKey = lastIdempotencyKey; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<ProductionOrderMaterial> getMaterials() { return materials; }
    public void setMaterials(List<ProductionOrderMaterial> materials) { this.materials = materials; }

    public List<ProductionWorkReport> getReports() { return reports; }
    public void setReports(List<ProductionWorkReport> reports) { this.reports = reports; }
}
