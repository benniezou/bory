package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 生产工单详情聚合视图：主档 + 齐套明细 + 短缺穿透建议 + 父子工单树。
 *
 * @author bory
 * @date 2026-12-03
 */
public class ProductionOrderDetailVO
{
    private String id;
    private String moNo;
    private String moType;
    private String sourceType;
    private String sourceOrderNo;
    private String mrpBatchNo;
    private String parentOrderId;
    private String parentOrderNo;
    private Integer bomLevel;
    private Integer timeFenceLocked;
    private String workshopSiteId;
    private String workshopSiteName;
    private String productId;
    private String productCode;
    private String productName;
    private String specModel;
    private String baseUom;
    private BigDecimal planQty;
    private BigDecimal completedQty;
    private BigDecimal scrapQty;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planStartDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planEndDate;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualStartTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualEndTime;
    private String moStatus;
    private String materialReserveStatus;
    private Integer kittingShortageCount;
    private Integer priority;
    private String voidReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime voidTime;
    private String voidBy;
    private Integer version;
    private List<KittingRowVO> kittingDetails;
    private List<ShortageImpactVO> shortageSuggestions;
    private List<OrderTreeNodeVO> orderTree;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMoNo() { return moNo; }
    public void setMoNo(String moNo) { this.moNo = moNo; }
    public String getMoType() { return moType; }
    public void setMoType(String moType) { this.moType = moType; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceOrderNo() { return sourceOrderNo; }
    public void setSourceOrderNo(String sourceOrderNo) { this.sourceOrderNo = sourceOrderNo; }
    public String getMrpBatchNo() { return mrpBatchNo; }
    public void setMrpBatchNo(String mrpBatchNo) { this.mrpBatchNo = mrpBatchNo; }
    public String getParentOrderId() { return parentOrderId; }
    public void setParentOrderId(String parentOrderId) { this.parentOrderId = parentOrderId; }
    public String getParentOrderNo() { return parentOrderNo; }
    public void setParentOrderNo(String parentOrderNo) { this.parentOrderNo = parentOrderNo; }
    public Integer getBomLevel() { return bomLevel; }
    public void setBomLevel(Integer bomLevel) { this.bomLevel = bomLevel; }
    public Integer getTimeFenceLocked() { return timeFenceLocked; }
    public void setTimeFenceLocked(Integer timeFenceLocked) { this.timeFenceLocked = timeFenceLocked; }
    public String getWorkshopSiteId() { return workshopSiteId; }
    public void setWorkshopSiteId(String workshopSiteId) { this.workshopSiteId = workshopSiteId; }
    public String getWorkshopSiteName() { return workshopSiteName; }
    public void setWorkshopSiteName(String workshopSiteName) { this.workshopSiteName = workshopSiteName; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }
    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }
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
    public List<KittingRowVO> getKittingDetails() { return kittingDetails; }
    public void setKittingDetails(List<KittingRowVO> kittingDetails) { this.kittingDetails = kittingDetails; }
    public List<ShortageImpactVO> getShortageSuggestions() { return shortageSuggestions; }
    public void setShortageSuggestions(List<ShortageImpactVO> shortageSuggestions) { this.shortageSuggestions = shortageSuggestions; }
    public List<OrderTreeNodeVO> getOrderTree() { return orderTree; }
    public void setOrderTree(List<OrderTreeNodeVO> orderTree) { this.orderTree = orderTree; }

    /** 齐套明细行（复用 production_order_material，不另建齐套表） */
    public static class KittingRowVO
    {
        private String lineId;
        private String materialCode;
        private String materialName;
        private String baseUom;
        private BigDecimal requiredQty;
        private BigDecimal reservedQty;
        private BigDecimal issuedQty;
        private BigDecimal shortageQty;
        private String kittingStatus;

        public String getLineId() { return lineId; }
        public void setLineId(String lineId) { this.lineId = lineId; }
        public String getMaterialCode() { return materialCode; }
        public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }
        public String getMaterialName() { return materialName; }
        public void setMaterialName(String materialName) { this.materialName = materialName; }
        public String getBaseUom() { return baseUom; }
        public void setBaseUom(String baseUom) { this.baseUom = baseUom; }
        public BigDecimal getRequiredQty() { return requiredQty; }
        public void setRequiredQty(BigDecimal requiredQty) { this.requiredQty = requiredQty; }
        public BigDecimal getReservedQty() { return reservedQty; }
        public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }
        public BigDecimal getIssuedQty() { return issuedQty; }
        public void setIssuedQty(BigDecimal issuedQty) { this.issuedQty = issuedQty; }
        public BigDecimal getShortageQty() { return shortageQty; }
        public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }
        public String getKittingStatus() { return kittingStatus; }
        public void setKittingStatus(String kittingStatus) { this.kittingStatus = kittingStatus; }
    }

    /** 缺料穿透建议：缺口影响最近的父工单 */
    public static class ShortageImpactVO
    {
        private String materialCode;
        private String materialName;
        private BigDecimal shortageQty;
        private String impactedMoNo;
        private String impactedProductCode;
        private String impactedProductName;
        private Integer impactedBomLevel;
        private String suggestedAction;
        private String suggestedActionLabel;
        private String suggestionDetail;
        private String riskLevel;

        public String getMaterialCode() { return materialCode; }
        public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }
        public String getMaterialName() { return materialName; }
        public void setMaterialName(String materialName) { this.materialName = materialName; }
        public BigDecimal getShortageQty() { return shortageQty; }
        public void setShortageQty(BigDecimal shortageQty) { this.shortageQty = shortageQty; }
        public String getImpactedMoNo() { return impactedMoNo; }
        public void setImpactedMoNo(String impactedMoNo) { this.impactedMoNo = impactedMoNo; }
        public String getImpactedProductCode() { return impactedProductCode; }
        public void setImpactedProductCode(String impactedProductCode) { this.impactedProductCode = impactedProductCode; }
        public String getImpactedProductName() { return impactedProductName; }
        public void setImpactedProductName(String impactedProductName) { this.impactedProductName = impactedProductName; }
        public Integer getImpactedBomLevel() { return impactedBomLevel; }
        public void setImpactedBomLevel(Integer impactedBomLevel) { this.impactedBomLevel = impactedBomLevel; }
        public String getSuggestedAction() { return suggestedAction; }
        public void setSuggestedAction(String suggestedAction) { this.suggestedAction = suggestedAction; }
        public String getSuggestedActionLabel() { return suggestedActionLabel; }
        public void setSuggestedActionLabel(String suggestedActionLabel) { this.suggestedActionLabel = suggestedActionLabel; }
        public String getSuggestionDetail() { return suggestionDetail; }
        public void setSuggestionDetail(String suggestionDetail) { this.suggestionDetail = suggestionDetail; }
        public String getRiskLevel() { return riskLevel; }
        public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    }

    /** 父子工单树节点 */
    public static class OrderTreeNodeVO
    {
        private String id;
        private String moNo;
        private String productCode;
        private String productName;
        private Integer bomLevel;
        private BigDecimal planQty;
        private BigDecimal completedQty;
        private LocalDate planStartDate;
        private LocalDate planEndDate;
        private String moStatus;
        private String materialReserveStatus;
        private Boolean current;
        private List<OrderTreeNodeVO> children;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getMoNo() { return moNo; }
        public void setMoNo(String moNo) { this.moNo = moNo; }
        public String getProductCode() { return productCode; }
        public void setProductCode(String productCode) { this.productCode = productCode; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public Integer getBomLevel() { return bomLevel; }
        public void setBomLevel(Integer bomLevel) { this.bomLevel = bomLevel; }
        public BigDecimal getPlanQty() { return planQty; }
        public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }
        public BigDecimal getCompletedQty() { return completedQty; }
        public void setCompletedQty(BigDecimal completedQty) { this.completedQty = completedQty; }
        public LocalDate getPlanStartDate() { return planStartDate; }
        public void setPlanStartDate(LocalDate planStartDate) { this.planStartDate = planStartDate; }
        public LocalDate getPlanEndDate() { return planEndDate; }
        public void setPlanEndDate(LocalDate planEndDate) { this.planEndDate = planEndDate; }
        public String getMoStatus() { return moStatus; }
        public void setMoStatus(String moStatus) { this.moStatus = moStatus; }
        public String getMaterialReserveStatus() { return materialReserveStatus; }
        public void setMaterialReserveStatus(String materialReserveStatus) { this.materialReserveStatus = materialReserveStatus; }
        public Boolean getCurrent() { return current; }
        public void setCurrent(Boolean current) { this.current = current; }
        public List<OrderTreeNodeVO> getChildren() { return children; }
        public void setChildren(List<OrderTreeNodeVO> children) { this.children = children; }
    }
}
