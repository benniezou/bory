package com.bory.scm.supplier.supply.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * SCM G08 供应商物料及供货资格请求对象。
 */
public final class ScmSupplierSupplyDtos
{
    private ScmSupplierSupplyDtos()
    {
    }

    public static class MaterialQuery
    {
        private String keyword;
        private Long supplierId;
        private Long materialId;
        private String cooperationStatus;
        private String cooperationType;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }
        public String getCooperationStatus() { return cooperationStatus; }
        public void setCooperationStatus(String cooperationStatus) { this.cooperationStatus = cooperationStatus; }
        public String getCooperationType() { return cooperationType; }
        public void setCooperationType(String cooperationType) { this.cooperationType = cooperationType; }
    }

    public record MaterialSaveRequest(
            @NotNull(message = "供应商ID不能为空") Long supplierId,
            @NotNull(message = "物料ID不能为空") Long materialId,
            @NotBlank(message = "合作类型不能为空")
            @Size(max = 32, message = "合作类型长度不能超过32") String cooperationType,
            @Size(max = 1000, message = "备注长度不能超过1000") String remark)
    {
    }

    public record MaterialUpdateRequest(
            @NotBlank(message = "合作类型不能为空")
            @Size(max = 32, message = "合作类型长度不能超过32") String cooperationType,
            @Size(max = 1000, message = "备注长度不能超过1000") String remark)
    {
    }

    public static class QualificationQuery
    {
        private String keyword;
        private Long supplierId;
        private Long materialId;
        private Long sourceId;
        private Long sourceSiteId;
        private String qualificationStatus;
        private String receiveScopeType;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }
        public Long getSourceId() { return sourceId; }
        public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
        public Long getSourceSiteId() { return sourceSiteId; }
        public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
        public String getQualificationStatus() { return qualificationStatus; }
        public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }
        public String getReceiveScopeType() { return receiveScopeType; }
        public void setReceiveScopeType(String receiveScopeType) { this.receiveScopeType = receiveScopeType; }
    }

    public static class ApplyQuery
    {
        private String keyword;
        private Long supplierId;
        private Long supplyQualificationId;
        private String applyType;
        private String applyStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public Long getSupplyQualificationId() { return supplyQualificationId; }
        public void setSupplyQualificationId(Long supplyQualificationId) { this.supplyQualificationId = supplyQualificationId; }
        public String getApplyType() { return applyType; }
        public void setApplyType(String applyType) { this.applyType = applyType; }
        public String getApplyStatus() { return applyStatus; }
        public void setApplyStatus(String applyStatus) { this.applyStatus = applyStatus; }
    }

    public record ShippingSiteInput(
            @NotNull(message = "发货地点ID不能为空") Long supplierSiteId,
            Integer isPrimary)
    {
    }

    public record ApplySaveRequest(
            Long supplyQualificationId,
            @NotNull(message = "供应商ID不能为空") Long supplierId,
            @NotNull(message = "供应商物料关系ID不能为空") Long supplierMaterialId,
            @NotNull(message = "物料ID不能为空") Long materialId,
            @NotNull(message = "生产来源主体ID不能为空") Long sourceId,
            @NotNull(message = "生产来源关系ID不能为空") Long sourceRelId,
            @NotNull(message = "生产地点ID不能为空") Long sourceSiteId,
            @NotBlank(message = "申请类型不能为空") String applyType,
            @NotBlank(message = "申请原因不能为空")
            @Size(max = 1000, message = "申请原因长度不能超过1000") String applyReason,
            @NotBlank(message = "接收范围类型不能为空") String receiveScopeType,
            List<Long> receiveLocationIds,
            List<@Valid ShippingSiteInput> shippingSites,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt)
    {
    }

    public record ReviewRequest(
            @NotBlank(message = "审核结果不能为空") String reviewResult,
            @Size(max = 1000, message = "审核意见长度不能超过1000") String reviewComment)
    {
    }
}
