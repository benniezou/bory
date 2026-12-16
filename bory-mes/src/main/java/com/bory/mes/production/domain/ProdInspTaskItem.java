package com.bory.mes.production.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 巡检任务现场实测明细，对应数据库表 prod_insp_task_item
 * <p>
 * 建任务时按 QMS 检验方案项目展开为快照行，之后方案改版不影响已生成任务；
 * 执行时回填实测值/定性结果/异常描述，单项判定由服务端按上下限重算，不信任前端结论。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("prod_insp_task_item")
public class ProdInspTaskItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联巡检任务ID（prod_insp_task.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId;

    /** 关联检验方案项目ID（qm_inspection_plan_item.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baselineItemId;

    /** 检验项目编码快照 */
    private String itemCode;

    /** 检验项目名称快照 */
    private String itemName;

    /** 值类型：字典 prod_insp_value_type（NUMERIC/BOOLEAN/TEXT） */
    private String valueType;

    /** 标准值快照 */
    private BigDecimal standardVal;

    /** 上限值 USL 快照 */
    private BigDecimal upperLimit;

    /** 下限值 LSL 快照 */
    private BigDecimal lowerLimit;

    /** 计量单位快照 */
    private String unit;

    /** 检测标准描述快照 */
    private String inspectionMethod;

    /** 是否必检项：1是 0否 */
    private String isMandatory;

    /** 实际测量数值（定量有效） */
    private BigDecimal measuredVal;

    /** 定性结果：字典 prod_insp_qualitative_val（NORMAL/ABNORMAL/NA） */
    private String qualitativeVal;

    /** 单项判定：字典 prod_insp_item_result（UNCHECKED/PASS/FAIL） */
    private String itemResult;

    /** 异常现象描述（不合格时必填） */
    private String defectDesc;

    /** 现场拍照附件URL（逗号分隔） */
    private String attachmentUrls;

    /** 排序号 */
    private Integer sortOrder;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }

    public Long getBaselineItemId() { return baselineItemId; }
    public void setBaselineItemId(Long baselineItemId) { this.baselineItemId = baselineItemId; }

    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getValueType() { return valueType; }
    public void setValueType(String valueType) { this.valueType = valueType; }

    public BigDecimal getStandardVal() { return standardVal; }
    public void setStandardVal(BigDecimal standardVal) { this.standardVal = standardVal; }

    public BigDecimal getUpperLimit() { return upperLimit; }
    public void setUpperLimit(BigDecimal upperLimit) { this.upperLimit = upperLimit; }

    public BigDecimal getLowerLimit() { return lowerLimit; }
    public void setLowerLimit(BigDecimal lowerLimit) { this.lowerLimit = lowerLimit; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getInspectionMethod() { return inspectionMethod; }
    public void setInspectionMethod(String inspectionMethod) { this.inspectionMethod = inspectionMethod; }

    public String getIsMandatory() { return isMandatory; }
    public void setIsMandatory(String isMandatory) { this.isMandatory = isMandatory; }

    public BigDecimal getMeasuredVal() { return measuredVal; }
    public void setMeasuredVal(BigDecimal measuredVal) { this.measuredVal = measuredVal; }

    public String getQualitativeVal() { return qualitativeVal; }
    public void setQualitativeVal(String qualitativeVal) { this.qualitativeVal = qualitativeVal; }

    public String getItemResult() { return itemResult; }
    public void setItemResult(String itemResult) { this.itemResult = itemResult; }

    public String getDefectDesc() { return defectDesc; }
    public void setDefectDesc(String defectDesc) { this.defectDesc = defectDesc; }

    public String getAttachmentUrls() { return attachmentUrls; }
    public void setAttachmentUrls(String attachmentUrls) { this.attachmentUrls = attachmentUrls; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
