package com.bory.gad.affair.mail.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 邮件快递登记列表查询条件。 */
public class MailQuery {

    private Long companyId;

    private String mailType;

    private String mailStatus;

    private String mailCategory;

    private Long recipientEmployeeId;

    /** 匹配登记编号/快递单号/收件人姓名 */
    private String keyword;

    /** 登记时间起（created_at） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dateFrom;

    /** 登记时间止（created_at） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMailType() { return mailType; }
    public void setMailType(String mailType) { this.mailType = mailType; }
    public String getMailStatus() { return mailStatus; }
    public void setMailStatus(String mailStatus) { this.mailStatus = mailStatus; }
    public String getMailCategory() { return mailCategory; }
    public void setMailCategory(String mailCategory) { this.mailCategory = mailCategory; }
    public Long getRecipientEmployeeId() { return recipientEmployeeId; }
    public void setRecipientEmployeeId(Long recipientEmployeeId) { this.recipientEmployeeId = recipientEmployeeId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getDateFrom() { return dateFrom; }
    public void setDateFrom(LocalDateTime dateFrom) { this.dateFrom = dateFrom; }
    public LocalDateTime getDateTo() { return dateTo; }
    public void setDateTo(LocalDateTime dateTo) { this.dateTo = dateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
