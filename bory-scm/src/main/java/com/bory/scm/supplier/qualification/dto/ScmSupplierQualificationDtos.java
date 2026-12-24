package com.bory.scm.supplier.qualification.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM G07 供应商资质域请求对象。
 */
public final class ScmSupplierQualificationDtos
{
    private ScmSupplierQualificationDtos()
    {
    }

    public static class TypeQuery
    {
        private String keyword;
        private String status;
        private String ownerType;
        private String qualificationCategory;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getOwnerType() { return ownerType; }
        public void setOwnerType(String ownerType) { this.ownerType = ownerType; }
        public String getQualificationCategory() { return qualificationCategory; }
        public void setQualificationCategory(String qualificationCategory) { this.qualificationCategory = qualificationCategory; }
    }

    public record TypeSaveRequest(
            @NotBlank(message = "资质类型编码不能为空")
            @Size(max = 48, message = "资质类型编码不能超过48个字符") String qualificationTypeCode,
            @NotBlank(message = "资质类型名称不能为空")
            @Size(max = 128, message = "资质类型名称不能超过128个字符") String qualificationTypeName,
            @NotBlank(message = "资质分类不能为空")
            @Size(max = 32, message = "资质分类不能超过32个字符") String qualificationCategory,
            @NotBlank(message = "资质归属主体类型不能为空")
            @Size(max = 24, message = "资质归属主体类型不能超过24个字符") String ownerType,
            @Size(max = 1000, message = "说明不能超过1000个字符") String description,
            Integer requiredReview,
            Integer expiryRequired,
            @Min(value = 0, message = "默认预警天数不能小于0") Integer defaultWarningDays,
            @Size(max = 32, message = "默认到期动作不能超过32个字符") String defaultExpiryAction,
            @Min(value = 0, message = "排序号不能小于0") Integer sortOrder)
    {
    }

    public static class RuleQuery
    {
        private String keyword;
        private String ruleCode;
        private String ruleStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getRuleCode() { return ruleCode; }
        public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
        public String getRuleStatus() { return ruleStatus; }
        public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    }

    public record RuleScopeInput(
            @Size(max = 24, message = "分类维度不能超过24个字符") String categoryDimension,
            Long categoryId,
            @Size(max = 48, message = "经营范围编码不能超过48个字符") String businessScopeCode,
            Long materialCategoryId,
            @Size(max = 24, message = "风险等级不能超过24个字符") String riskLevel,
            @NotNull(message = "资质类型ID不能为空") Long qualificationTypeId,
            @NotBlank(message = "资质归属主体类型不能为空") String ownerType,
            Integer requiredFlag,
            @Min(value = 0, message = "预警天数不能小于0") Integer warningDays,
            @Size(max = 32, message = "到期动作不能超过32个字符") String expiryAction,
            Integer isExclude)
    {
    }

    public record RuleSaveRequest(
            @NotBlank(message = "规则编码不能为空")
            @Size(max = 48, message = "规则编码不能超过48个字符") String ruleCode,
            @NotBlank(message = "规则名称不能为空")
            @Size(max = 128, message = "规则名称不能超过128个字符") String ruleName,
            @NotNull(message = "生效时间不能为空")
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @Min(value = 0, message = "优先级不能小于0") Integer priority,
            @Size(max = 1000, message = "说明不能超过1000个字符") String description,
            @NotEmpty(message = "资质规则适用范围不能为空")
            List<@Valid RuleScopeInput> scopes)
    {
    }

    public static class QualificationQuery
    {
        private String keyword;
        private String ownerType;
        private Long ownerId;
        private Long qualificationTypeId;
        private String qualificationStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getOwnerType() { return ownerType; }
        public void setOwnerType(String ownerType) { this.ownerType = ownerType; }
        public Long getOwnerId() { return ownerId; }
        public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
        public Long getQualificationTypeId() { return qualificationTypeId; }
        public void setQualificationTypeId(Long qualificationTypeId) { this.qualificationTypeId = qualificationTypeId; }
        public String getQualificationStatus() { return qualificationStatus; }
        public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }
    }

    public record VersionScopeInput(
            @NotBlank(message = "适用范围类型不能为空") String scopeType,
            Long materialCategoryId,
            Long materialId,
            @Size(max = 48, message = "经营范围编码不能超过48个字符") String businessScopeCode,
            Long sourceSiteId)
    {
    }

    public record VersionSaveRequest(
            @Size(max = 128, message = "证书编号不能超过128个字符") String certificateNo,
            @Size(max = 200, message = "发证机构不能超过200个字符") String issuingAuthority,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate issueDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate effectiveDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate expireDate,
            @NotNull(message = "证据文件ID不能为空") Long fileId,
            List<@Valid VersionScopeInput> scopes)
    {
    }

    public record QualificationCreateRequest(
            @NotBlank(message = "资质归属主体类型不能为空") String ownerType,
            @NotNull(message = "资质归属主体ID不能为空") Long ownerId,
            @NotNull(message = "资质类型ID不能为空") Long qualificationTypeId,
            @NotBlank(message = "资质名称不能为空")
            @Size(max = 200, message = "资质名称不能超过200个字符") String qualificationName,
            @NotNull(message = "资质版本资料不能为空") @Valid VersionSaveRequest version)
    {
    }

    public record ReviewRequest(
            @NotBlank(message = "审核结果不能为空") String reviewResult,
            @Size(max = 1000, message = "审核意见不能超过1000个字符") String reviewComment,
            @Size(max = 1000, message = "驳回原因不能超过1000个字符") String rejectedReason)
    {
    }
}
