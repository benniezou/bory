package com.bory.mes.production.domain.vo;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 建议转采购申请结果
 * <p>
 * 一次提交只产出一张采购申请，requisitionNo 回写给用户的申请单号，前端据此提示并刷新列表。
 * 任一建议状态不符即整单回滚，不存在「部分成功」，故结果里只有单号与行数。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpConvertResultVO
{
    /** 生成的采购申请ID（purchase_requisition.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long requisitionId;

    /** 生成的采购申请单号（PR-YYYYMM-XXXXX） */
    private String requisitionNo;

    /** 申请明细行数，等于本次转成的建议条数 */
    private int lineCount;

    public Long getRequisitionId() { return requisitionId; }
    public void setRequisitionId(Long requisitionId) { this.requisitionId = requisitionId; }

    public String getRequisitionNo() { return requisitionNo; }
    public void setRequisitionNo(String requisitionNo) { this.requisitionNo = requisitionNo; }

    public int getLineCount() { return lineCount; }
    public void setLineCount(int lineCount) { this.lineCount = lineCount; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("requisitionId", getRequisitionId())
                .append("requisitionNo", getRequisitionNo())
                .append("lineCount", getLineCount())
                .toString();
    }
}
