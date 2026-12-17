package com.bory.gad.vehicle.cost.dto;

/** 车辆费用归集结果登记请求（GAD-10 交接回执）。 */
public class VehicleExpenseSyncResultRequest {

    /** 目标模块只有成功时必填 */
    private Long targetRecordId;

    /** SUCCESS / FAILED */
    private String syncStatus;

    private String resultMessage;

    public Long getTargetRecordId() { return targetRecordId; }
    public void setTargetRecordId(Long targetRecordId) { this.targetRecordId = targetRecordId; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public String getResultMessage() { return resultMessage; }
    public void setResultMessage(String resultMessage) { this.resultMessage = resultMessage; }
}
