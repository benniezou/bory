package com.bory.scm.supplier.strategy.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

public final class ScmSupplierStrategyDtos
{
    private ScmSupplierStrategyDtos()
    {
    }

    public static class StrategyQuery
    {
        private String keyword;
        private Long supplierId;
        private String strategyType;
        private String strategyStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getStrategyType() { return strategyType; }
        public void setStrategyType(String strategyType) { this.strategyType = strategyType; }
        public String getStrategyStatus() { return strategyStatus; }
        public void setStrategyStatus(String strategyStatus) { this.strategyStatus = strategyStatus; }
    }

    public record ScopeInput(
            @NotBlank String targetType,
            Long targetId,
            Long materialId,
            Long materialCategoryId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId,
            String businessScopeCode,
            String scopeMode,
            Integer priority)
    {
    }

    public record StrategyCreateRequest(
            @NotBlank String strategyName,
            Long supplierId,
            @NotBlank String strategyType,
            Integer priority,
            String description,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            @NotEmpty @Valid List<ScopeInput> scopes)
    {
    }

    public record StrategyVersionCreateRequest(
            @NotBlank String strategyType,
            Integer priority,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            @NotEmpty @Valid List<ScopeInput> scopes)
    {
    }

    public record StrategyResolveRequest(
            Long supplierId,
            Long materialId,
            Long materialCategoryId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId,
            String businessScopeCode)
    {
    }
}
