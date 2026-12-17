package com.bory.gad.dorm.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** GAD 宿舍检查执行记录（gad_dormitory_inspection）。 */
@TableName("gad_dormitory_inspection")
public class DormInspection implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("inspection_no")
    private String inspectionNo;

    @TableField("plan_id")
    private Long planId;

    @TableField("building_id")
    private Long buildingId;

    @TableField("floor_id")
    private Long floorId;

    @TableField("room_id")
    private Long roomId;

    @TableField("inspection_type")
    private String inspectionType;

    @TableField("inspection_at")
    private LocalDateTime inspectionAt;

    @TableField("inspector_employee_id")
    private Long inspectorEmployeeId;

    @TableField("inspected_employee_id")
    private Long inspectedEmployeeId;

    @TableField("total_score")
    private BigDecimal totalScore;

    @TableField("inspection_result")
    private String inspectionResult;

    @TableField("overall_remark")
    private String overallRemark;

    @TableField("verified_by")
    private Long verifiedBy;

    @TableField("verified_at")
    private LocalDateTime verifiedAt;

    @TableField("status")
    private String status;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getInspectionNo() { return inspectionNo; }
    public void setInspectionNo(String inspectionNo) { this.inspectionNo = inspectionNo; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public LocalDateTime getInspectionAt() { return inspectionAt; }
    public void setInspectionAt(LocalDateTime inspectionAt) { this.inspectionAt = inspectionAt; }
    public Long getInspectorEmployeeId() { return inspectorEmployeeId; }
    public void setInspectorEmployeeId(Long inspectorEmployeeId) { this.inspectorEmployeeId = inspectorEmployeeId; }
    public Long getInspectedEmployeeId() { return inspectedEmployeeId; }
    public void setInspectedEmployeeId(Long inspectedEmployeeId) { this.inspectedEmployeeId = inspectedEmployeeId; }
    public BigDecimal getTotalScore() { return totalScore; }
    public void setTotalScore(BigDecimal totalScore) { this.totalScore = totalScore; }
    public String getInspectionResult() { return inspectionResult; }
    public void setInspectionResult(String inspectionResult) { this.inspectionResult = inspectionResult; }
    public String getOverallRemark() { return overallRemark; }
    public void setOverallRemark(String overallRemark) { this.overallRemark = overallRemark; }
    public Long getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
