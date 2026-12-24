package com.bory.gad.dorm.fee.dto;

/** 宿舍费用归集成功回写请求（写 target_record_id/result_message，联动账单 SYNCED）。 */
public class DormExpenseSyncSuccessRequest {

    /** GAD-10 目标费用记录ID（必填，>0） */
    private Long targetRecordId;

    /** 处理结果说明（可选，缺省 "SUCCESS"） */
    private String resultMessage;

    public Long getTargetRecordId() { return targetRecordId; }
    public void setTargetRecordId(Long targetRecordId) { this.targetRecordId = targetRecordId; }
    public String getResultMessage() { return resultMessage; }
    public void setResultMessage(String resultMessage) { this.resultMessage = resultMessage; }
}
