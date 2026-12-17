package com.bory.gad.base.idempotency.vo;

/**
 * 幂等占用结果视图。
 *
 * <p>acquired=true 表示本次成功占用（新建或失败重试复位），调用方应继续处理业务；
 * replayed=true 表示命中已成功记录，直接返回原处理结果快照与 businessId；
 * 两者均为 false 表示同键正在处理中，不得重复执行。
 */
public class IdempotencyAcquireVO {

    private boolean acquired;

    private boolean replayed;

    private IdempotencyRecordVO record;

    public boolean isAcquired() { return acquired; }
    public void setAcquired(boolean acquired) { this.acquired = acquired; }
    public boolean isReplayed() { return replayed; }
    public void setReplayed(boolean replayed) { this.replayed = replayed; }
    public IdempotencyRecordVO getRecord() { return record; }
    public void setRecord(IdempotencyRecordVO record) { this.record = record; }
}
