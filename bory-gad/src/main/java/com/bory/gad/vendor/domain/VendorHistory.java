package com.bory.gad.vendor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作历史 gad_service_provider_history（追加式）。
 *
 * <p><b>本表不提供 update/delete 业务入口</b>：Mapper 继承 BaseMapper 会带出
 * updateById/deleteById，但应用层不得调用，Controller 也不得暴露对应端点。
 * 自检脚本会检查本模块没有对历史表的 update/delete 调用。
 *
 * <p>before_snapshot / after_snapshot 是 MySQL JSON 列，这里用 String 承载。
 * 写入前必须是合法 JSON（非法 JSON 会被 MySQL 直接拒绝，不会静默截断）；
 * 不做字符串拼接 SQL —— 一律走参数绑定。
 */
@TableName("gad_service_provider_history")
public class VendorHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("service_provider_id")
    private Long vendorId;

    /** CREATED / UPDATED / ACTIVATED / SUSPENDED / CLOSED 等。 */
    @TableField("operation_type")
    private String operationType;

    @TableField("operation_code")
    private String operationCode;

    @TableField("operation_description")
    private String operationDescription;

    @TableField("before_snapshot")
    private String beforeSnapshot;

    @TableField("after_snapshot")
    private String afterSnapshot;

    @TableField("request_id")
    private String requestId;

    @TableField("idempotency_key")
    private String idempotencyKey;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("operator_name_snapshot")
    private String operatorNameSnapshot;

    @TableField("operated_at")
    private LocalDateTime operatedAt;

    public VendorHistory() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVendorId() {
        return vendorId;
    }

    public void setVendorId(Long vendorId) {
        this.vendorId = vendorId;
    }

    public String getOperationType() {
        return operationType;
    }

    public void setOperationType(String operationType) {
        this.operationType = operationType;
    }

    public String getOperationCode() {
        return operationCode;
    }

    public void setOperationCode(String operationCode) {
        this.operationCode = operationCode;
    }

    public String getOperationDescription() {
        return operationDescription;
    }

    public void setOperationDescription(String operationDescription) {
        this.operationDescription = operationDescription;
    }

    public String getBeforeSnapshot() {
        return beforeSnapshot;
    }

    public void setBeforeSnapshot(String beforeSnapshot) {
        this.beforeSnapshot = beforeSnapshot;
    }

    public String getAfterSnapshot() {
        return afterSnapshot;
    }

    public void setAfterSnapshot(String afterSnapshot) {
        this.afterSnapshot = afterSnapshot;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public Long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Long operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorNameSnapshot() {
        return operatorNameSnapshot;
    }

    public void setOperatorNameSnapshot(String operatorNameSnapshot) {
        this.operatorNameSnapshot = operatorNameSnapshot;
    }

    public LocalDateTime getOperatedAt() {
        return operatedAt;
    }

    public void setOperatedAt(LocalDateTime operatedAt) {
        this.operatedAt = operatedAt;
    }
}
