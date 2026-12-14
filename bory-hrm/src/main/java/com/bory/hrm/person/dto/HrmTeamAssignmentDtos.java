package com.bory.hrm.person.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 班组派工出入参 DTO（静态内嵌类，与 HrmPersonDtos 惯例一致）。
 * <p>
 * productionTeamId 仅逻辑引用生产模块班组主数据（不建 FK、不依赖 bory-mes）；
 * create 时 assignmentType/sourceType 缺省 PRIMARY/HRM，状态强制 ACTIVE；
 * update 可改 team/期间/状态，employeeId/employmentId/assignmentType/sourceType 冻结。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class HrmTeamAssignmentDtos
{
    private HrmTeamAssignmentDtos()
    {
    }

    /** 班组派工新增入参 */
    public static class TeamAssignmentSaveDTO
    {
        /** 员工ID（须存在且本公司） */
        @NotNull(message = "员工ID不能为空")
        private Long employeeId;

        /** 用工关系ID（须存在、本公司、ACTIVE 且员工匹配） */
        @NotNull(message = "用工关系ID不能为空")
        private Long employmentId;

        /** 生产班组ID（仅逻辑引用，不建 FK、不依赖 bory-mes） */
        @NotNull(message = "生产班组ID不能为空")
        private Long productionTeamId;

        /** 派工类型：PRIMARY/PART_TIME/TEMPORARY（默认 PRIMARY） */
        @Size(max = 20, message = "派工类型长度不能超过20个字符")
        private String assignmentType;

        /** 开始日期（含） */
        @NotNull(message = "开始日期不能为空")
        private LocalDate startDate;

        /** 结束日期（含），null = 长期有效 */
        private LocalDate endDate;

        /** 来源类型：默认 HRM */
        @Size(max = 20, message = "来源类型长度不能超过20个字符")
        private String sourceType;

        /** 备注 */
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

        public Long getEmployeeId()
        {
            return employeeId;
        }

        public void setEmployeeId(Long employeeId)
        {
            this.employeeId = employeeId;
        }

        public Long getEmploymentId()
        {
            return employmentId;
        }

        public void setEmploymentId(Long employmentId)
        {
            this.employmentId = employmentId;
        }

        public Long getProductionTeamId()
        {
            return productionTeamId;
        }

        public void setProductionTeamId(Long productionTeamId)
        {
            this.productionTeamId = productionTeamId;
        }

        public String getAssignmentType()
        {
            return assignmentType;
        }

        public void setAssignmentType(String assignmentType)
        {
            this.assignmentType = assignmentType;
        }

        public LocalDate getStartDate()
        {
            return startDate;
        }

        public void setStartDate(LocalDate startDate)
        {
            this.startDate = startDate;
        }

        public LocalDate getEndDate()
        {
            return endDate;
        }

        public void setEndDate(LocalDate endDate)
        {
            this.endDate = endDate;
        }

        public String getSourceType()
        {
            return sourceType;
        }

        public void setSourceType(String sourceType)
        {
            this.sourceType = sourceType;
        }

        public String getRemark()
        {
            return remark;
        }

        public void setRemark(String remark)
        {
            this.remark = remark;
        }
    }

    /** 班组派工修改入参：可改 team/期间/状态；employeeId/employmentId 冻结 */
    public static class TeamAssignmentUpdateDTO
    {
        /** 派工ID */
        @NotNull(message = "派工ID不能为空")
        private Long id;

        /** 生产班组ID（null = 不修改；变更时重跑期间重叠） */
        private Long productionTeamId;

        /** 开始日期（null = 不修改；变更时重跑期间重叠） */
        private LocalDate startDate;

        /** 结束日期（含），null = 清空为长期有效（ALWAYS 更新） */
        private LocalDate endDate;

        /** 派工状态：ACTIVE/CLOSED（null = 不修改） */
        @Size(max = 20, message = "派工状态长度不能超过20个字符")
        private String assignmentStatus;

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public Long getProductionTeamId()
        {
            return productionTeamId;
        }

        public void setProductionTeamId(Long productionTeamId)
        {
            this.productionTeamId = productionTeamId;
        }

        public LocalDate getStartDate()
        {
            return startDate;
        }

        public void setStartDate(LocalDate startDate)
        {
            this.startDate = startDate;
        }

        public LocalDate getEndDate()
        {
            return endDate;
        }

        public void setEndDate(LocalDate endDate)
        {
            this.endDate = endDate;
        }

        public String getAssignmentStatus()
        {
            return assignmentStatus;
        }

        public void setAssignmentStatus(String assignmentStatus)
        {
            this.assignmentStatus = assignmentStatus;
        }
    }
}
