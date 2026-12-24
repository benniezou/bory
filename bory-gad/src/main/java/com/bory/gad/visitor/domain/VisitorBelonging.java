package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 访客携带物品登记（表 gad_visitor_belonging，GAD-05 05.9）。
 *
 * <p>登记（REGISTERED）→ 放行确认（APPROVED/REJECTED）→ 离厂核对（EXITED）。
 * 物品登记编号由编码引擎发号（GAD_VISITOR_BELONGING → GAD-VB-XXXXXX）。
 */
@TableName("gad_visitor_belonging")
public class VisitorBelonging implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_REGISTERED = "REGISTERED";

    public static final String STATUS_APPROVED = "APPROVED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_EXITED = "EXITED";

    public static final String RESULT_APPROVED = "APPROVED";

    public static final String RESULT_REJECTED = "REJECTED";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_BELONGING";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;


    @TableField("appointment_id")
    private Long appointmentId;

    @TableField("checkin_id")
    private Long checkinId;

    @TableField("belonging_no")
    private String belongingNo;

    @TableField("belonging_type")
    private String belongingType;

    @TableField("belonging_name")
    private String belongingName;

    @TableField("specification")
    private String specification;

    @TableField("serial_no")
    private String serialNo;

    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("unit_code")
    private String unitCode;

    @TableField("entry_status")
    private String entryStatus;

    @TableField("approval_result")
    private String approvalResult;

    @TableField("approved_by")
    private Long approvedBy;

    @TableField("approved_at")
    private LocalDateTime approvedAt;

    @TableField("exit_checked")
    private Integer exitChecked;

    @TableField("exit_checked_by")
    private Long exitCheckedBy;

    @TableField("exit_checked_at")
    private LocalDateTime exitCheckedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getBelongingNo() { return belongingNo; }
    public void setBelongingNo(String belongingNo) { this.belongingNo = belongingNo; }
    public String getBelongingType() { return belongingType; }
    public void setBelongingType(String belongingType) { this.belongingType = belongingType; }
    public String getBelongingName() { return belongingName; }
    public void setBelongingName(String belongingName) { this.belongingName = belongingName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getEntryStatus() { return entryStatus; }
    public void setEntryStatus(String entryStatus) { this.entryStatus = entryStatus; }
    public String getApprovalResult() { return approvalResult; }
    public void setApprovalResult(String approvalResult) { this.approvalResult = approvalResult; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public Integer getExitChecked() { return exitChecked; }
    public void setExitChecked(Integer exitChecked) { this.exitChecked = exitChecked; }
    public Long getExitCheckedBy() { return exitCheckedBy; }
    public void setExitCheckedBy(Long exitCheckedBy) { this.exitCheckedBy = exitCheckedBy; }
    public LocalDateTime getExitCheckedAt() { return exitCheckedAt; }
    public void setExitCheckedAt(LocalDateTime exitCheckedAt) { this.exitCheckedAt = exitCheckedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
