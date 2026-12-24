package com.bory.scm.supplier.change.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * SCM G05 供应商档案变更请求对象。
 */
public final class ScmSupplierChangeDtos
{
    private ScmSupplierChangeDtos()
    {
    }

    public static class ChangeQuery
    {
        private String keyword;
        private Long supplierId;
        private String changeType;
        private String changeStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getChangeType() { return changeType; }
        public void setChangeType(String changeType) { this.changeType = changeType; }
        public String getChangeStatus() { return changeStatus; }
        public void setChangeStatus(String changeStatus) { this.changeStatus = changeStatus; }
    }

    public record ChangeItemInput(
            @NotBlank(message = "变更字段路径不能为空")
            @Size(max = 200, message = "变更字段路径不能超过200个字符") String fieldPath,
            @Size(max = 20000, message = "原值不能超过20000个字符") String oldValue,
            @Size(max = 20000, message = "新值不能超过20000个字符") String newValue,
            @NotBlank(message = "变更类别不能为空") String changeCategory)
    {
    }

    public record ChangeSaveRequest(
            Long supplierId,
            @NotBlank(message = "变更类型不能为空") String changeType,
            @NotBlank(message = "变更原因不能为空")
            @Size(max = 1000, message = "变更原因不能超过1000个字符") String changeReason,
            @NotEmpty(message = "变更明细不能为空") List<@Valid ChangeItemInput> items)
    {
    }

    public record ChangeActionRequest(
            @Size(max = 1000, message = "操作原因不能超过1000个字符") String reason)
    {
    }

    public record ChangeReviewRequest(
            Integer reviewRound,
            @NotBlank(message = "审核结果不能为空") String reviewResult,
            @Size(max = 1000, message = "审核意见不能超过1000个字符") String reviewComment)
    {
    }
}
