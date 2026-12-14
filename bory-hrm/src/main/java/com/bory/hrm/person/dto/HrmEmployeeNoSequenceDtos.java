package com.bory.hrm.person.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 分类工号序列出入参 DTO（静态内嵌类，与组织域 HrmOrgDtos 惯例一致）。
 * <p>
 * 编辑仅允许修改 numberPrefix/numberWidth/status 三字段：companyId 来自
 * HrmCompanyContext，numberType 建行后不可变更，currentValue 只由
 * HrmNoSequenceService 取号推进，均不开放前端输入。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class HrmEmployeeNoSequenceDtos
{
    private HrmEmployeeNoSequenceDtos()
    {
    }

    /** 工号序列编辑入参 */
    public static class UpdateDTO
    {
        /** 序列ID（必填） */
        @NotNull(message = "序列ID不能为空")
        private Long id;

        /** 号段前缀（列宽 VARCHAR(10)） */
        @NotBlank(message = "号段前缀不能为空")
        @Size(max = 10, message = "号段前缀长度不能超过10个字符")
        private String numberPrefix;

        /** 流水号补零宽度（1~20） */
        @NotNull(message = "流水号宽度不能为空")
        @Min(value = 1, message = "流水号宽度不能小于1")
        @Max(value = 20, message = "流水号宽度不能大于20")
        private Integer numberWidth;

        /** 状态：ACTIVE/INACTIVE（可选，null 表示不修改） */
        @Pattern(regexp = "ACTIVE|INACTIVE", message = "状态只能为 ACTIVE 或 INACTIVE")
        private String status;

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public String getNumberPrefix()
        {
            return numberPrefix;
        }

        public void setNumberPrefix(String numberPrefix)
        {
            this.numberPrefix = numberPrefix;
        }

        public Integer getNumberWidth()
        {
            return numberWidth;
        }

        public void setNumberWidth(Integer numberWidth)
        {
            this.numberWidth = numberWidth;
        }

        public String getStatus()
        {
            return status;
        }

        public void setStatus(String status)
        {
            this.status = status;
        }
    }
}
