package com.bory.gad.dorm.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** GAD 宿舍检查结果明细（gad_dormitory_inspection_result，无 company_id，经检查记录校验归属）。 */
@TableName("gad_dormitory_inspection_result")
public class DormInspectionResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("inspection_id")
    private Long inspectionId;

    @TableField("inspection_item_id")
    private Long inspectionItemId;

    @TableField("item_name_snapshot")
    private String itemNameSnapshot;

    @TableField("result_value")
    private String resultValue;

    @TableField("score")
    private BigDecimal score;

    @TableField("finding_description")
    private String findingDescription;

    @TableField("rectification_required")
    private Integer rectificationRequired;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getInspectionId() { return inspectionId; }
    public void setInspectionId(Long inspectionId) { this.inspectionId = inspectionId; }
    public Long getInspectionItemId() { return inspectionItemId; }
    public void setInspectionItemId(Long inspectionItemId) { this.inspectionItemId = inspectionItemId; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getResultValue() { return resultValue; }
    public void setResultValue(String resultValue) { this.resultValue = resultValue; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public String getFindingDescription() { return findingDescription; }
    public void setFindingDescription(String findingDescription) { this.findingDescription = findingDescription; }
    public Integer getRectificationRequired() { return rectificationRequired; }
    public void setRectificationRequired(Integer rectificationRequired) { this.rectificationRequired = rectificationRequired; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
