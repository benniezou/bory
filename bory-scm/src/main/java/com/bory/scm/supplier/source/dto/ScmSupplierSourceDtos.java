package com.bory.scm.supplier.source.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * SCM G03 生产来源域请求对象。
 */
public final class ScmSupplierSourceDtos
{
    private ScmSupplierSourceDtos()
    {
    }

    public static class Query
    {
        private String keyword;
        private String sourceType;
        private String verificationStatus;
        private String cooperationStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getSourceType() { return sourceType; }
        public void setSourceType(String sourceType) { this.sourceType = sourceType; }
        public String getVerificationStatus() { return verificationStatus; }
        public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
        public String getCooperationStatus() { return cooperationStatus; }
        public void setCooperationStatus(String cooperationStatus) { this.cooperationStatus = cooperationStatus; }
    }

    public record SaveRequest(
            @NotBlank(message = "生产来源主体名称不能为空")
            @Size(max = 200, message = "生产来源主体名称不能超过200个字符") String sourceName,
            @NotBlank(message = "生产来源类型不能为空") String sourceType,
            @Size(max = 2, message = "注册国家/地区代码不能超过2个字符") String registrationCountryCode,
            @Size(max = 100, message = "注册编号不能超过100个字符") String registrationNo,
            @Size(max = 100, message = "法定代表人不能超过100个字符") String legalRepresentative,
            @Size(max = 500, message = "注册地址不能超过500个字符") String registeredAddress,
            String verificationStatus,
            String cooperationStatus,
            Integer version,
            @Size(max = 500, message = "变更原因不能超过500个字符") String changeReason)
    {
    }

    public static class RelationQuery
    {
        private Long supplierId;
        private Long sourceId;
        private String relationshipType;
        private String relationshipStatus;
        private String verificationStatus;
        private Boolean includeHistory;

        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public Long getSourceId() { return sourceId; }
        public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
        public String getRelationshipType() { return relationshipType; }
        public void setRelationshipType(String relationshipType) { this.relationshipType = relationshipType; }
        public String getRelationshipStatus() { return relationshipStatus; }
        public void setRelationshipStatus(String relationshipStatus) { this.relationshipStatus = relationshipStatus; }
        public String getVerificationStatus() { return verificationStatus; }
        public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
        public Boolean getIncludeHistory() { return includeHistory; }
        public void setIncludeHistory(Boolean includeHistory) { this.includeHistory = includeHistory; }
    }

    public record RelationSaveRequest(
            Long supplierId,
            Long sourceId,
            @NotBlank(message = "合作关系类型不能为空") String relationshipType,
            @Size(max = 128, message = "授权编号不能超过128个字符") String authorizationNo,
            Long authorizationFileId,
            String verificationStatus,
            String relationshipStatus,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            Integer versionNo)
    {
    }

    public static class SiteQuery
    {
        private Long sourceId;
        private String keyword;
        private String siteStatus;
        private String verificationStatus;

        public Long getSourceId() { return sourceId; }
        public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getSiteStatus() { return siteStatus; }
        public void setSiteStatus(String siteStatus) { this.siteStatus = siteStatus; }
        public String getVerificationStatus() { return verificationStatus; }
        public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    }

    public record SiteSaveRequest(
            Long sourceId,
            @NotBlank(message = "生产地点名称不能为空")
            @Size(max = 128, message = "生产地点名称不能超过128个字符") String sourceSiteName,
            @Size(max = 2, message = "国家/地区代码不能超过2个字符") String countryCode,
            @Size(max = 100, message = "省/州不能超过100个字符") String province,
            @Size(max = 100, message = "城市不能超过100个字符") String city,
            @Size(max = 500, message = "详细地址不能超过500个字符") String address,
            @Size(max = 1000, message = "生产范围不能超过1000个字符") String productionScope,
            String verificationStatus,
            String siteStatus,
            Integer version,
            @Size(max = 500, message = "变更原因不能超过500个字符") String changeReason)
    {
    }
}
