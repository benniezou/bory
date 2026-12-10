package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 项目样品试制表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_prototype")
public class PmProjectPrototype extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 试制编号 */
    @TableField("prototype_no")
    private String prototypeNo;
    /** 试制轮次 */
    @TableField("prototype_round")
    private Integer prototypeRound;
    /** 项目唯一BOM主档 */
    @TableField("bom_id")
    private Long bomId;
    /** 试制使用版本 */
    @TableField("bom_version_id")
    private Long bomVersionId;
    /** 计划样品数量 */
    @TableField("planned_qty")
    private BigDecimal plannedQty;
    /** 实际完成数量 */
    @TableField("actual_qty")
    private BigDecimal actualQty;
    /** 计划完成日期 */
    @TableField("planned_date")
    private LocalDate plannedDate;
    /** 实际完成日期 */
    @TableField("actual_date")
    private LocalDate actualDate;
    /** 测试状态 */
    @TableField("test_status")
    private String testStatus;
    /** 客户反馈状态 */
    @TableField("customer_feedback_status")
    private String customerFeedbackStatus;
    /** 试制结果摘要 */
    @TableField("result_summary")
    private String resultSummary;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突) */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getPrototypeNo() { return prototypeNo; }
    public void setPrototypeNo(String prototypeNo) { this.prototypeNo = prototypeNo; }
    public Integer getPrototypeRound() { return prototypeRound; }
    public void setPrototypeRound(Integer prototypeRound) { this.prototypeRound = prototypeRound; }
    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }
    public Long getBomVersionId() { return bomVersionId; }
    public void setBomVersionId(Long bomVersionId) { this.bomVersionId = bomVersionId; }
    public BigDecimal getPlannedQty() { return plannedQty; }
    public void setPlannedQty(BigDecimal plannedQty) { this.plannedQty = plannedQty; }
    public BigDecimal getActualQty() { return actualQty; }
    public void setActualQty(BigDecimal actualQty) { this.actualQty = actualQty; }
    public LocalDate getPlannedDate() { return plannedDate; }
    public void setPlannedDate(LocalDate plannedDate) { this.plannedDate = plannedDate; }
    public LocalDate getActualDate() { return actualDate; }
    public void setActualDate(LocalDate actualDate) { this.actualDate = actualDate; }
    public String getTestStatus() { return testStatus; }
    public void setTestStatus(String testStatus) { this.testStatus = testStatus; }
    public String getCustomerFeedbackStatus() { return customerFeedbackStatus; }
    public void setCustomerFeedbackStatus(String customerFeedbackStatus) { this.customerFeedbackStatus = customerFeedbackStatus; }
    public String getResultSummary() { return resultSummary; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
