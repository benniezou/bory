package com.bory.gad.vehicle.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.gad.common.domain.AppendOnlyEntity;

import java.math.BigDecimal;

/**
 * 车辆状态变更历史 gad_vehicle_status_history。
 *
 * <p>继承 {@link AppendOnlyEntity}：只有 create_by + changed_at，
 * **没有** update_by / update_time / del_flag。历史可改可删，等于没有历史。
 *
 * <p>idempotencyKey 是唯一键。状态机重试、消息重投、用户连点两次「报废」，
 * 都可能对同一台车写两条一模一样的变更记录；有了这个键，第二条直接被数据库挡掉。
 */
@TableName("gad_vehicle_status_history")
public class VehicleStatusHistory extends AppendOnlyEntity {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("vehicle_id")
    private Long vehicleId;

    /** 建档时为空。 */
    @TableField("from_status")
    private String fromStatus;

    @TableField("to_status")
    private String toStatus;

    /** 必填，不允许空串 —— 一条说不清原因的状态变更没有追溯价值。 */
    @TableField("change_reason")
    private String changeReason;

    @TableField("source_doc_type")
    private String sourceDocType;

    @TableField("source_doc_id")
    private Long sourceDocId;

    @TableField("mileage_at_change")
    private BigDecimal mileageAtChange;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("operator_name")
    private String operatorName;

    /** 幂等键：vehicle_id|from|to|source_doc_type|source_doc_id|时间戳。 */
    @TableField("idempotency_key")
    private String idempotencyKey;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId) {
        this.vehicleId = vehicleId;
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

    public String getChangeReason() {
        return changeReason;
    }

    public void setChangeReason(String changeReason) {
        this.changeReason = changeReason;
    }

    public String getSourceDocType() {
        return sourceDocType;
    }

    public void setSourceDocType(String sourceDocType) {
        this.sourceDocType = sourceDocType;
    }

    public Long getSourceDocId() {
        return sourceDocId;
    }

    public void setSourceDocId(Long sourceDocId) {
        this.sourceDocId = sourceDocId;
    }

    public BigDecimal getMileageAtChange() {
        return mileageAtChange;
    }

    public void setMileageAtChange(BigDecimal mileageAtChange) {
        this.mileageAtChange = mileageAtChange;
    }

    public Long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Long operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }

    public void setOperatorName(String operatorName) {
        this.operatorName = operatorName;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
}
