package com.bory.gad.affair.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政巡检结果明细（表 gad_admin_inspection_result）。
 *
 * <p>result_status：PASS/FAIL/NOT_APPLICABLE；FAIL 必须填写问题描述；
 * rectification_required=1 仅允许出现在 FAIL 项，巡检完成时自动生成整改记录。
 */
@TableName("gad_admin_inspection_result")
public class AffairInspectionResult implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("inspection_record_id")
    private Long inspectionRecordId;

    @TableField("inspection_item_id")
    private Long inspectionItemId;

    @TableField("item_name_snapshot")
    private String itemNameSnapshot;

    @TableField("value_range")
    private String valueRange;

    @TableField("result_value")
    private String resultValue;

    @TableField("obtained_value")
    private String obtainedValue;

    @TableField("actual_value")
    private String actualValue;

    @TableField("result_status")
    private String resultStatus;

    @TableField("problem_description")
    private String problemDescription;

    @TableField("rectification_required")
    private Integer rectificationRequired;

    @TableField("file_relation_id")
    private Long fileRelationId;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getInspectionRecordId() { return inspectionRecordId; }
    public void setInspectionRecordId(Long inspectionRecordId) { this.inspectionRecordId = inspectionRecordId; }
    public Long getInspectionItemId() { return inspectionItemId; }
    public void setInspectionItemId(Long inspectionItemId) { this.inspectionItemId = inspectionItemId; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getValueRange() { return valueRange; }
    public void setValueRange(String valueRange) { this.valueRange = valueRange; }
    public String getResultValue() { return resultValue; }
    public void setResultValue(String resultValue) { this.resultValue = resultValue; }
    public String getObtainedValue() { return obtainedValue; }
    public void setObtainedValue(String obtainedValue) { this.obtainedValue = obtainedValue; }
    public String getActualValue() { return actualValue; }
    public void setActualValue(String actualValue) { this.actualValue = actualValue; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public Integer getRectificationRequired() { return rectificationRequired; }
    public void setRectificationRequired(Integer rectificationRequired) { this.rectificationRequired = rectificationRequired; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
