package com.bory.mes.mold.domain.dto;

/**
 * 寿命台账分页查询（design §7.3：模具/变动类型/时间范围）。
 * 时间按 yyyy-MM-dd 传入，服务端按 [beginTime 00:00:00, endTime 23:59:59] 闭区间过滤。
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldLifeRecordQuery
{
    /** 模具ID（精确） */
    private Long moldId;

    /** 变动类型：INITIAL/USAGE/ADJUST/REVERSAL（精确） */
    private String changeType;

    /** 开始日期（yyyy-MM-dd） */
    private String beginTime;

    /** 结束日期（yyyy-MM-dd） */
    private String endTime;

    public Long getMoldId() { return moldId; }
    public void setMoldId(Long moldId) { this.moldId = moldId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getBeginTime() { return beginTime; }
    public void setBeginTime(String beginTime) { this.beginTime = beginTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }
}
