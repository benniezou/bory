package com.bory.crm.analysis.dto;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import com.bory.common.core.domain.BaseEntity;

/**
 * CRM 经营分析只读查询条件。
 *
 * <p>所有查询对象均继承 {@link BaseEntity}，以便由 {@code CrmDataScopeSupport.applyListScope}
 * 写入 {@code params.dataScope} 供 Mapper XML 拼接数据范围。</p>
 */
public final class CrmAnalysisDtos
{
    private CrmAnalysisDtos()
    {
    }

    public static class AnalysisQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        private LocalDate beginDate;

        @DateTimeFormat(pattern = "yyyy-MM-dd")
        private LocalDate endDate;

        private Long customerId;
        private Long ownerEmployeeId;
        private Long deptId;

        public LocalDate getBeginDate() { return beginDate; }
        public void setBeginDate(LocalDate beginDate) { this.beginDate = beginDate; }
        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public Long getDeptId() { return deptId; }
        public void setDeptId(Long deptId) { this.deptId = deptId; }
    }

    public static class CustomerQuery extends AnalysisQuery
    {
        private static final long serialVersionUID = 1L;

        private String customerStatus;

        public String getCustomerStatus() { return customerStatus; }
        public void setCustomerStatus(String customerStatus) { this.customerStatus = customerStatus; }
    }

    public static class SalesQuery extends AnalysisQuery
    {
        private static final long serialVersionUID = 1L;
    }

    public static class ContractQuery extends AnalysisQuery
    {
        private static final long serialVersionUID = 1L;

        private String contractStatus;

        public String getContractStatus() { return contractStatus; }
        public void setContractStatus(String contractStatus) { this.contractStatus = contractStatus; }
    }

    public static class ReceivableQuery extends AnalysisQuery
    {
        private static final long serialVersionUID = 1L;

        private Long contractId;
        private String planStatus;
        private String paymentStatus;

        public Long getContractId() { return contractId; }
        public void setContractId(Long contractId) { this.contractId = contractId; }
        public String getPlanStatus() { return planStatus; }
        public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
        public String getPaymentStatus() { return paymentStatus; }
        public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    }

    public static class InvoiceQuery extends AnalysisQuery
    {
        private static final long serialVersionUID = 1L;

        private String applicationStatus;

        public String getApplicationStatus() { return applicationStatus; }
        public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    }

    public static class ServiceQuery extends AnalysisQuery
    {
        private static final long serialVersionUID = 1L;

        private String ticketStatus;
        private String ticketType;
        private String problemCategory;

        public String getTicketStatus() { return ticketStatus; }
        public void setTicketStatus(String ticketStatus) { this.ticketStatus = ticketStatus; }
        public String getTicketType() { return ticketType; }
        public void setTicketType(String ticketType) { this.ticketType = ticketType; }
        public String getProblemCategory() { return problemCategory; }
        public void setProblemCategory(String problemCategory) { this.problemCategory = problemCategory; }
    }
}
