package com.bory.pm.domain.vo;

import com.bory.common.annotation.Excel;
import com.bory.pm.domain.PmProject;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 项目导出行
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmProjectExportVO
{
    @Excel(name = "项目编号", width = 18)
    private String projectNo;
    @Excel(name = "项目名称", width = 30)
    private String projectName;
    @Excel(name = "客户名称", width = 25)
    private String customerName;
    @Excel(name = "项目负责人ID")
    private Long ownerUserId;
    @Excel(name = "优先级")
    private String priority;
    @Excel(name = "项目状态")
    private String status;
    @Excel(name = "计划开始", width = 12, dateFormat = "yyyy-MM-dd")
    private LocalDate planStartDate;
    @Excel(name = "计划结束", width = 12, dateFormat = "yyyy-MM-dd")
    private LocalDate planEndDate;
    @Excel(name = "进度(%)")
    private BigDecimal progressPercent;

    public static PmProjectExportVO from(PmProject project)
    {
        PmProjectExportVO vo = new PmProjectExportVO();
        vo.projectNo = project.getProjectNo();
        vo.projectName = project.getProjectName();
        vo.customerName = project.getCustomerName();
        vo.ownerUserId = project.getOwnerUserId();
        vo.priority = project.getPriority();
        vo.status = project.getStatus();
        vo.planStartDate = project.getPlanStartDate();
        vo.planEndDate = project.getPlanEndDate();
        vo.progressPercent = project.getProgressPercent();
        return vo;
    }

    public String getProjectNo() { return projectNo; }
    public void setProjectNo(String projectNo) { this.projectNo = projectNo; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getPlanStartDate() { return planStartDate; }
    public void setPlanStartDate(LocalDate planStartDate) { this.planStartDate = planStartDate; }
    public LocalDate getPlanEndDate() { return planEndDate; }
    public void setPlanEndDate(LocalDate planEndDate) { this.planEndDate = planEndDate; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
}
