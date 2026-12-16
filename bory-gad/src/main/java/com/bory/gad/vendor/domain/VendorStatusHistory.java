package com.bory.gad.vendor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 状态变更历史 gad_service_provider_status_history（追加式）。
 *
 * <p>idempotency_key 在 DDL 里有全局唯一索引 uk_gad_sp_status_idempotency，
 * 作为「同一请求重复提交」的第二道防线。写入时若撞唯一键，
 * 说明该幂等键已被使用，应用层必须按重复请求处理而不是重试。
 */
@TableName("gad_service_provider_status_history")
public class VendorStatusHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("service_provider_id")
    private Long vendorId;

    /** NULL 表示建档时的首个状态。 */
    @TableField("from_status")
    private String fromStatus;

    @TableField("to_status")
    private String toStatus;

    /** ACTIVATE / SUSPEND / CLOSE。 */
    @TableField("action_code")
    private String actionCode;

    /** 允许为 NULL：前端启用动作的原因是可选的（见 DDL C-04）。 */
    @TableField("reason")
    private String reason;

    @TableField("before_version")
    private Integer beforeVersion;

    @TableField("after_version")
    private Integer afterVersion;

    @TableField("idempotency_key")
    private String idempotencyKey;

    @TableField("request_id")
    private String requestId;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("operator_name_snapshot")
    private String operatorNameSnapshot;

    @TableField("operated_at")
    private LocalDateTime operatedAt;

    public VendorStatusHistory() {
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

    public String getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(String fromStatus) {
        this.fromStatus = fromStatus;
    }

    public String getToStatus() {
        return toStatus;
    }

    public void setToStatus(String toStatus) {
        this.toStatus = toStatus;
    }

    public String getActionCode() {
        return actionCode;
    }

    public void setActionCode(String actionCode) {
        this.actionCode = actionCode;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Integer getBeforeVersion() {
        return beforeVersion;
    }

    public void setBeforeVersion(Integer beforeVersion) {
        this.beforeVersion = beforeVersion;
    }

    public Integer getAfterVersion() {
        return afterVersion;
    }

    public void setAfterVersion(Integer afterVersion) {
        this.afterVersion = afterVersion;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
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
