package com.bory.gad.canteen.finance.dto;

/** 餐厅费用归集成功回写请求（写 target_record_id/result_message，联动费用 SYNCED）。 */
public class CanteenExpenseSyncSuccessRequest {

    /** GAD-10 目标费用记录ID（必填，>0） */
    private Long targetRecordId;

    /** 处理结果说明（可选，缺省 "SUCCESS"） */
    private String resultMessage;

    public Long getTargetRecordId() { return targetRecordId; }
    public void setTargetRecordId(Long targetRecordId) { this.targetRecordId = targetRecordId; }
    public String getResultMessage() { return resultMessage; }
    public void setResultMessage(String resultMessage) { this.resultMessage = resultMessage; }
}
