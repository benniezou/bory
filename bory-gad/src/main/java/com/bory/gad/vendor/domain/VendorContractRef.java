package com.bory.gad.vendor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同关联引用 gad_service_provider_contract_ref。
 *
 * <p><b>不是合同主档</b>：只存关联关系 + 签合同时的快照。
 * 金额、付款、发票、变更一律回合同模块取，这里多存一个金额列就是第二份真相。
 *
 * <p>该表在规格里标注「可选」：合同模块能提供稳定的「按服务商反查合同」接口时，
 * 本表可以不建。当前按可建可空处理，代码保留但应用服务不主动写入。
 */
@TableName("gad_service_provider_contract_ref")
public class VendorContractRef implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("service_provider_id")
    private Long vendorId;

    @TableField("contract_id")
    private Long contractId;

    @TableField("contract_no_snapshot")
    private String contractNoSnapshot;

    @TableField("contract_name_snapshot")
    private String contractNameSnapshot;

    @TableField("contract_status_snapshot")
    private String contractStatusSnapshot;

    @TableField("contract_start_date")
    private LocalDate contractStartDate;

    @TableField("contract_end_date")
    private LocalDate contractEndDate;

    /** ACTIVE / ENDED / REMOVED。 */
    @TableField("relation_status")
    private String relationStatus;

    @TableField("snapshot_at")
    private LocalDateTime snapshotAt;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public VendorContractRef() {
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

    public Long getContractId() {
        return contractId;
    }

    public void setContractId(Long contractId) {
        this.contractId = contractId;
    }

    public String getContractNoSnapshot() {
        return contractNoSnapshot;
    }

    public void setContractNoSnapshot(String contractNoSnapshot) {
        this.contractNoSnapshot = contractNoSnapshot;
    }

    public String getContractNameSnapshot() {
        return contractNameSnapshot;
    }

    public void setContractNameSnapshot(String contractNameSnapshot) {
        this.contractNameSnapshot = contractNameSnapshot;
    }

    public String getContractStatusSnapshot() {
        return contractStatusSnapshot;
    }

    public void setContractStatusSnapshot(String contractStatusSnapshot) {
        this.contractStatusSnapshot = contractStatusSnapshot;
    }

    public LocalDate getContractStartDate() {
        return contractStartDate;
    }

    public void setContractStartDate(LocalDate contractStartDate) {
        this.contractStartDate = contractStartDate;
    }

    public LocalDate getContractEndDate() {
        return contractEndDate;
    }

    public void setContractEndDate(LocalDate contractEndDate) {
        this.contractEndDate = contractEndDate;
    }

    public String getRelationStatus() {
        return relationStatus;
    }

    public void setRelationStatus(String relationStatus) {
        this.relationStatus = relationStatus;
    }

    public LocalDateTime getSnapshotAt() {
        return snapshotAt;
    }

    public void setSnapshotAt(LocalDateTime snapshotAt) {
        this.snapshotAt = snapshotAt;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(Long updatedBy) {
        this.updatedBy = updatedBy;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
