package com.bory.scm.supplier.admission.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM G04 供应商准入域请求对象。
 */
public final class ScmSupplierAdmissionDtos
{
    private ScmSupplierAdmissionDtos()
    {
    }

    public static class AdmissionQuery
    {
        private String keyword;
        private String admissionStatus;
        private String applicantType;
        private Long supplierId;
        private Long createdSupplierId;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getAdmissionStatus() { return admissionStatus; }
        public void setAdmissionStatus(String admissionStatus) { this.admissionStatus = admissionStatus; }
        public String getApplicantType() { return applicantType; }
        public void setApplicantType(String applicantType) { this.applicantType = applicantType; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public Long getCreatedSupplierId() { return createdSupplierId; }
        public void setCreatedSupplierId(Long createdSupplierId) { this.createdSupplierId = createdSupplierId; }
    }

    public record CategorySelection(
            @NotNull(message = "分类ID不能为空") Long categoryId,
            Integer isPrimary)
    {
    }

    public record AdmissionSaveRequest(
            Long supplierId,
            @NotBlank(message = "申请企业名称不能为空")
            @Size(max = 200, message = "申请企业名称不能超过200个字符") String proposedSupplierName,
            @Size(max = 200, message = "供应商英文名称不能超过200个字符") String supplierNameEn,
            @Size(max = 100, message = "供应商简称不能超过100个字符") String supplierShortName,
            @Size(max = 2, message = "注册国家/地区代码不能超过2个字符") String registrationCountryCode,
            @Size(max = 32, message = "注册证件类型不能超过32个字符") String registrationType,
            @Size(max = 128, message = "注册编号不能超过128个字符") String registrationNo,
            @Size(max = 100, message = "法定代表人不能超过100个字符") String legalRepresentative,
            @Size(max = 500, message = "注册地址不能超过500个字符") String registeredAddress,
            @Size(max = 500, message = "经营地址不能超过500个字符") String businessAddress,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate establishmentDate,
            @DecimalMin(value = "0", message = "注册资本不能为负数")
            @Digits(integer = 14, fraction = 6, message = "注册资本最多14位整数、6位小数") BigDecimal registeredCapital,
            @Size(max = 3, message = "注册资本币种不能超过3个字符") String registeredCapitalCurrency,
            @Size(max = 10000, message = "经营范围不能超过10000个字符") String businessScope,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remark,
            @Valid List<CategorySelection> categories,
            List<@Size(max = 48, message = "合作范围编码不能超过48个字符") String> businessScopeCodes,
            List<Long> materialCategoryIds)
    {
    }

    public record AdmissionActionRequest(
            @Size(max = 1000, message = "原因不能超过1000个字符") String reason)
    {
    }

    public record ReviewRequest(
            @NotNull(message = "审核层级不能为空") Integer stepNo,
            @NotBlank(message = "审核结果不能为空") String reviewResult,
            @Size(max = 1000, message = "审核意见不能超过1000个字符") String reviewComment,
            Integer reviewRound)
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
            @NotBlank(message = "分类维度不能为空") String categoryDimension,
            @NotNull(message = "分类ID不能为空") Long categoryId,
            @Size(max = 48, message = "合作范围编码不能超过48个字符") String businessScopeCode,
            Long materialCategoryId,
            Integer isExclude)
    {
    }

    public record RuleStepInput(
            @NotNull(message = "审核层级不能为空") Integer stepNo,
            Long departmentId,
            @NotBlank(message = "审核权限编码不能为空")
            @Size(max = 128, message = "审核权限编码不能超过128个字符") String permissionCode,
            Integer requiredFlag)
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
            @NotNull(message = "最大审核层级不能为空") Integer maxReviewLevel,
            @NotEmpty(message = "准入规则适用范围不能为空") List<@Valid RuleScopeInput> scopes,
            @NotEmpty(message = "准入审核环节不能为空") List<@Valid RuleStepInput> steps)
    {
    }
}
