package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客离厂登记（表 gad_visitor_checkout，GAD-05 05.10）。
 *
 * <p>离访以出口刷证为准，接待人确认仅辅助；一次入访至多一次有效离厂（唯一键 checkin_id）。
 * 表无 created_by 与 del_flag，以 DDL 为准。
 */
@TableName("gad_visitor_checkout")
public class VisitorCheckout implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String RESULT_NORMAL = "NORMAL";

    public static final String RESULT_EXCEPTION = "EXCEPTION";

    public static final String RESULT_REQUIRES_REVIEW = "REQUIRES_REVIEW";

    public static final String METHOD_MANUAL = "MANUAL";

    public static final String METHOD_CARD = "CARD";

    public static final String METHOD_DEVICE = "DEVICE";

    public static final String METHOD_QR = "QR";

    public static final String METHOD_OTHER = "OTHER";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_CHECKOUT";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("checkout_no")
    private String checkoutNo;

    @TableField("checkin_id")
    private Long checkinId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("checkout_at")
    private LocalDateTime checkoutAt;

    @TableField("checkout_gate_location_id")
    private Long checkoutGateLocationId;

    @TableField("checkout_method")
    private String checkoutMethod;

    @TableField("pass_returned")
    private Integer passReturned;

    @TableField("belongings_checked")
    private Integer belongingsChecked;

    @TableField("vehicle_checked")
    private Integer vehicleChecked;

    @TableField("host_confirmed")
    private Integer hostConfirmed;

    @TableField("checkout_operator_id")
    private Long checkoutOperatorId;

    @TableField("checkout_result")
    private String checkoutResult;

    @TableField("exception_note")
    private String exceptionNote;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCheckoutNo() { return checkoutNo; }
    public void setCheckoutNo(String checkoutNo) { this.checkoutNo = checkoutNo; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public LocalDateTime getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(LocalDateTime checkoutAt) { this.checkoutAt = checkoutAt; }
    public Long getCheckoutGateLocationId() { return checkoutGateLocationId; }
    public void setCheckoutGateLocationId(Long checkoutGateLocationId) { this.checkoutGateLocationId = checkoutGateLocationId; }
    public String getCheckoutMethod() { return checkoutMethod; }
    public void setCheckoutMethod(String checkoutMethod) { this.checkoutMethod = checkoutMethod; }
    public Integer getPassReturned() { return passReturned; }
    public void setPassReturned(Integer passReturned) { this.passReturned = passReturned; }
    public Integer getBelongingsChecked() { return belongingsChecked; }
    public void setBelongingsChecked(Integer belongingsChecked) { this.belongingsChecked = belongingsChecked; }
    public Integer getVehicleChecked() { return vehicleChecked; }
    public void setVehicleChecked(Integer vehicleChecked) { this.vehicleChecked = vehicleChecked; }
    public Integer getHostConfirmed() { return hostConfirmed; }
    public void setHostConfirmed(Integer hostConfirmed) { this.hostConfirmed = hostConfirmed; }
    public Long getCheckoutOperatorId() { return checkoutOperatorId; }
    public void setCheckoutOperatorId(Long checkoutOperatorId) { this.checkoutOperatorId = checkoutOperatorId; }
    public String getCheckoutResult() { return checkoutResult; }
    public void setCheckoutResult(String checkoutResult) { this.checkoutResult = checkoutResult; }
    public String getExceptionNote() { return exceptionNote; }
    public void setExceptionNote(String exceptionNote) { this.exceptionNote = exceptionNote; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
}
