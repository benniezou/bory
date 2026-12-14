package com.bory.hrm.person.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 劳动合同出入参 DTO（静态内嵌类，与 HrmPersonDtos/HrmPositionDtos 惯例一致）。
 * <p>
 * 不携带 companyId / contractNo / delFlag / 审计字段：公司归属来自 HrmCompanyContext，
 * 合同号由服务端取号（"HT" + 雪花ID）。update 冻结 employeeId/employmentId/contractNo，
 * 可改日期/状态/签署方/提醒天数/终止信息；状态白名单在服务层收口
 * （DDL 无 CHECK，口径 {DRAFT, SIGNED, ACTIVE, EXPIRED, TERMINATED}）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class HrmContractDtos
{
    private HrmContractDtos()
    {
    }

    /** 合同新增入参 */
    public static class ContractSaveDTO
    {
        /** 员工ID（须存在且本公司） */
        @NotNull(message = "员工ID不能为空")
        private Long employeeId;

        /** 用工关系ID（须存在、本公司、ACTIVE 且员工匹配） */
        @NotNull(message = "用工关系ID不能为空")
        private Long employmentId;

        /** 合同类型（列宽 VARCHAR(30)） */
        @NotBlank(message = "合同类型不能为空")
        @Size(max = 30, message = "合同类型长度不能超过30个字符")
        private String contractType;

        /** 签署方类型（列宽 VARCHAR(20)） */
        @NotBlank(message = "签署方类型不能为空")
        @Size(max = 20, message = "签署方类型长度不能超过20个字符")
        private String signingPartyType;

        /** 签署方ID（可空） */
        private Long signingPartyId;

        /** 开始日期（含） */
        @NotNull(message = "开始日期不能为空")
        private LocalDate startDate;

        /** 结束日期（含），null = 无固定期限 */
        private LocalDate endDate;

        /** 签订日期 */
        private LocalDate signedDate;

        /** 合同状态：默认 DRAFT（服务层白名单收口） */
        @Size(max = 20, message = "合同状态长度不能超过20个字符")
        private String contractStatus;

        /** 到期提醒天数（默认 30） */
        @Min(value = 0, message = "提醒天数不能为负")
        private Integer renewalRemindDays;

        /** 合同附件ID（可空） */
        private Long attachmentId;

        /** 终止日期（可空） */
        private LocalDate terminationDate;

        /** 终止原因（列宽 VARCHAR(500)） */
        @Size(max = 500, message = "终止原因长度不能超过500个字符")
        private String terminationReason;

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

        public String getContractType()
        {
            return contractType;
        }

        public void setContractType(String contractType)
        {
            this.contractType = contractType;
        }

        public String getSigningPartyType()
        {
            return signingPartyType;
        }

        public void setSigningPartyType(String signingPartyType)
        {
            this.signingPartyType = signingPartyType;
        }

        public Long getSigningPartyId()
        {
            return signingPartyId;
        }

        public void setSigningPartyId(Long signingPartyId)
        {
            this.signingPartyId = signingPartyId;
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

        public LocalDate getSignedDate()
        {
            return signedDate;
        }

        public void setSignedDate(LocalDate signedDate)
        {
            this.signedDate = signedDate;
        }

        public String getContractStatus()
        {
            return contractStatus;
        }

        public void setContractStatus(String contractStatus)
        {
            this.contractStatus = contractStatus;
        }

        public Integer getRenewalRemindDays()
        {
            return renewalRemindDays;
        }

        public void setRenewalRemindDays(Integer renewalRemindDays)
        {
            this.renewalRemindDays = renewalRemindDays;
        }

        public Long getAttachmentId()
        {
            return attachmentId;
        }

        public void setAttachmentId(Long attachmentId)
        {
            this.attachmentId = attachmentId;
        }

        public LocalDate getTerminationDate()
        {
            return terminationDate;
        }

        public void setTerminationDate(LocalDate terminationDate)
        {
            this.terminationDate = terminationDate;
        }

        public String getTerminationReason()
        {
            return terminationReason;
        }

        public void setTerminationReason(String terminationReason)
        {
            this.terminationReason = terminationReason;
        }
    }

    /** 合同修改入参：employeeId/employmentId/contractNo/contractType 冻结，禁改 */
    public static class ContractUpdateDTO
    {
        /** 合同ID */
        @NotNull(message = "合同ID不能为空")
        private Long id;

        /** 开始日期（null = 不修改） */
        private LocalDate startDate;

        /** 结束日期（含），null = 清空为无固定期限（ALWAYS 更新） */
        private LocalDate endDate;

        /** 签订日期（null = 不修改） */
        private LocalDate signedDate;

        /** 合同状态（null = 不修改；服务层白名单收口） */
        @Size(max = 20, message = "合同状态长度不能超过20个字符")
        private String contractStatus;

        /** 签署方类型（null = 不修改） */
        @Size(max = 20, message = "签署方类型长度不能超过20个字符")
        private String signingPartyType;

        /** 签署方ID（null = 不修改） */
        private Long signingPartyId;

        /** 到期提醒天数（null = 不修改） */
        @Min(value = 0, message = "提醒天数不能为负")
        private Integer renewalRemindDays;

        /** 终止日期（null = 不修改） */
        private LocalDate terminationDate;

        /** 终止原因（null = 不修改） */
        @Size(max = 500, message = "终止原因长度不能超过500个字符")
        private String terminationReason;

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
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

        public LocalDate getSignedDate()
        {
            return signedDate;
        }

        public void setSignedDate(LocalDate signedDate)
        {
            this.signedDate = signedDate;
        }

        public String getContractStatus()
        {
            return contractStatus;
        }

        public void setContractStatus(String contractStatus)
        {
            this.contractStatus = contractStatus;
        }

        public String getSigningPartyType()
        {
            return signingPartyType;
        }

        public void setSigningPartyType(String signingPartyType)
        {
            this.signingPartyType = signingPartyType;
        }

        public Long getSigningPartyId()
        {
            return signingPartyId;
        }

        public void setSigningPartyId(Long signingPartyId)
        {
            this.signingPartyId = signingPartyId;
        }

        public Integer getRenewalRemindDays()
        {
            return renewalRemindDays;
        }

        public void setRenewalRemindDays(Integer renewalRemindDays)
        {
            this.renewalRemindDays = renewalRemindDays;
        }

        public LocalDate getTerminationDate()
        {
            return terminationDate;
        }

        public void setTerminationDate(LocalDate terminationDate)
        {
            this.terminationDate = terminationDate;
        }

        public String getTerminationReason()
        {
            return terminationReason;
        }

        public void setTerminationReason(String terminationReason)
        {
            this.terminationReason = terminationReason;
        }
    }
}
