package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;

/**
 * 巡检任务明细提交行
 * <p>
 * 只提交实测事实（数值/定性/异常描述/附件），单项判定由服务端按标准上下限重算；
 * taskItemId 必须属于当前任务，服务端拒绝跨任务写入。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class ProdInspTaskItemSubmitDTO
{
    /** 任务明细ID（prod_insp_task_item.id） */
    @NotNull(message = "提交的明细行缺少任务明细ID")
    private Long taskItemId;

    /** 实际测量数值（定量有效） */
    private BigDecimal measuredVal;

    /** 定性结果：NORMAL/ABNORMAL/NA */
    private String qualitativeVal;

    /** 异常现象描述（不合格时必填） */
    private String defectDesc;

    /** 现场拍照附件URL（逗号分隔） */
    private String attachmentUrls;

    /** 备注 */
    private String remark;

    public Long getTaskItemId() { return taskItemId; }
    public void setTaskItemId(Long taskItemId) { this.taskItemId = taskItemId; }

    public BigDecimal getMeasuredVal() { return measuredVal; }
    public void setMeasuredVal(BigDecimal measuredVal) { this.measuredVal = measuredVal; }

    public String getQualitativeVal() { return qualitativeVal; }
    public void setQualitativeVal(String qualitativeVal) { this.qualitativeVal = qualitativeVal; }

    public String getDefectDesc() { return defectDesc; }
    public void setDefectDesc(String defectDesc) { this.defectDesc = defectDesc; }

    public String getAttachmentUrls() { return attachmentUrls; }
    public void setAttachmentUrls(String attachmentUrls) { this.attachmentUrls = attachmentUrls; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
