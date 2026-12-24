package com.bory.scm.supplier.allocation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

public final class ScmSupplierAllocationDtos
{
    private ScmSupplierAllocationDtos()
    {
    }

    public static class PolicyQuery
    {
        private String keyword;
        private String allocationScope;
        private String allocationMethod;
        private String allocationStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getAllocationScope() { return allocationScope; }
        public void setAllocationScope(String allocationScope) { this.allocationScope = allocationScope; }
        public String getAllocationMethod() { return allocationMethod; }
        public void setAllocationMethod(String allocationMethod) { this.allocationMethod = allocationMethod; }
        public String getAllocationStatus() { return allocationStatus; }
        public void setAllocationStatus(String allocationStatus) { this.allocationStatus = allocationStatus; }
    }

    public record AllocationItemInput(
            @NotBlank String scopeType,
            Long supplierId,
            Long materialId,
            Long materialCategoryId,
            Long supplyQualificationId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId,
            String businessScopeCode,
            BigDecimal targetPercentage,
            BigDecimal minimumPercentage,
            BigDecimal maximumPercentage,
            BigDecimal targetQuantity,
            BigDecimal targetAmount,
            Integer priority)
    {
    }

    public record PolicyCreateRequest(
            @NotBlank String policyName,
            @NotBlank String allocationScope,
            @NotBlank String allocationMethod,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            String description,
            @NotEmpty @Valid List<AllocationItemInput> items)
    {
    }

    public record PolicyVersionCreateRequest(
            @NotBlank String allocationScope,
            @NotBlank String allocationMethod,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            @NotEmpty @Valid List<AllocationItemInput> items)
    {
    }
}
