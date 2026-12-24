package com.bory.scm.supplier.master.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM G01 供应商主档请求对象。
 */
public final class ScmSupplierMasterDtos
{
    private ScmSupplierMasterDtos()
    {
    }

    public static class Query
    {
        private String keyword;
        private String supplierCode;
        private String supplierName;
        private String admissionStatus;
        private String cooperationStatus;
        private String riskLevel;
        private String managementLevelCode;
        private Long categoryId;
        private String categoryDimension;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getSupplierCode() { return supplierCode; }
        public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }
        public String getSupplierName() { return supplierName; }
        public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
        public String getAdmissionStatus() { return admissionStatus; }
        public void setAdmissionStatus(String admissionStatus) { this.admissionStatus = admissionStatus; }
        public String getCooperationStatus() { return cooperationStatus; }
        public void setCooperationStatus(String cooperationStatus) { this.cooperationStatus = cooperationStatus; }
        public String getRiskLevel() { return riskLevel; }
        public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
        public String getManagementLevelCode() { return managementLevelCode; }
        public void setManagementLevelCode(String managementLevelCode) { this.managementLevelCode = managementLevelCode; }
        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
        public String getCategoryDimension() { return categoryDimension; }
        public void setCategoryDimension(String categoryDimension) { this.categoryDimension = categoryDimension; }
    }

    public record CategorySelection(
            @NotNull(message = "分类ID不能为空") Long categoryId,
            Integer isPrimary)
    {
    }

    public record SaveRequest(
            @NotBlank(message = "供应商名称不能为空")
            @Size(max = 200, message = "供应商名称不能超过200个字符") String supplierName,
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
            List<CategorySelection> categories,
            Integer profileVersion,
            @Size(max = 500, message = "变更原因不能超过500个字符") String changeReason)
    {
    }
}
