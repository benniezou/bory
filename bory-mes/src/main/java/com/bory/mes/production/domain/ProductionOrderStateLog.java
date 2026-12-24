package com.bory.mes.production.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产工单状态流转与 MRP 联动审计日志，对应表 production_order_state_log
 * <p>
 * 不继承 BaseEntity：日志只追加不修改，operator/operate_time 按业务口径落列，
 * 不复用 create_by/update_by 语义。幂等键命中时直接返回工单当前快照，不重复流转。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@TableName("production_order_state_log")
public class ProductionOrderStateLog
{
    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 生产工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 生产工单号 */
    private String orderNo;

    /** 事件编码：RELEASE/PICK/REPORT/COMPLETE/VOID/MRP_PUSH_CREATE */
    private String eventCode;

    /** 变更前工单状态 */
    private String fromMoStatus;

    /** 变更后工单状态 */
    private String toMoStatus;

    /** 变更前齐套状态 */
    private String fromKitStatus;

    /** 变更后齐套状态 */
    private String toKitStatus;

    /** 幂等键 */
    private String idempotencyKey;

    /** 是否触发MRP重算：0否 1是 */
    private Integer mrpRecalcTriggered;

    /** 触发或关联的MRP批次号 */
    private String mrpBatchNo;

    /** 扩展上下文（JSON 字符串） */
    private String extPayload;

    /** 操作人 */
    private String operator;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public String getEventCode() { return eventCode; }
    public void setEventCode(String eventCode) { this.eventCode = eventCode; }

    public String getFromMoStatus() { return fromMoStatus; }
    public void setFromMoStatus(String fromMoStatus) { this.fromMoStatus = fromMoStatus; }

    public String getToMoStatus() { return toMoStatus; }
    public void setToMoStatus(String toMoStatus) { this.toMoStatus = toMoStatus; }

    public String getFromKitStatus() { return fromKitStatus; }
    public void setFromKitStatus(String fromKitStatus) { this.fromKitStatus = fromKitStatus; }

    public String getToKitStatus() { return toKitStatus; }
    public void setToKitStatus(String toKitStatus) { this.toKitStatus = toKitStatus; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public Integer getMrpRecalcTriggered() { return mrpRecalcTriggered; }
    public void setMrpRecalcTriggered(Integer mrpRecalcTriggered) { this.mrpRecalcTriggered = mrpRecalcTriggered; }

    public String getMrpBatchNo() { return mrpBatchNo; }
    public void setMrpBatchNo(String mrpBatchNo) { this.mrpBatchNo = mrpBatchNo; }

    public String getExtPayload() { return extPayload; }
    public void setExtPayload(String extPayload) { this.extPayload = extPayload; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public LocalDateTime getOperateTime() { return operateTime; }
    public void setOperateTime(LocalDateTime operateTime) { this.operateTime = operateTime; }
}
