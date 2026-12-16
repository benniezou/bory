package com.bory.gad.vendor.vo;

/**
 * 合同引用（gad_service_provider_contract_ref 的一行 = 一份合同的一次快照）。
 *
 * <p>不返回合同金额、付款状态等商务字段：合同模块才是真相，GAD 多存一份就会分叉。
 *
 * <p>合同最新状态由合同模块公开接口补充；接口不可用或查不到时
 * `latestStatusAvailable=false`，`contractStatus` 退回快照值，并给出原因，
 * 绝不把「查不到」显示成「合同不存在」。
 *
 * <p>字段全部按真实 DDL：本表用 `contract_id BIGINT`，没有
 * `contract_module_code` / `external_contract_id` 两列（规格稿按多模块设计，与库不符）。
 */
public class VendorContractVO {

    private String id;

    private String contractId;

    private String contractNo;

    private String contractName;

    /** 展示用：有最新状态时取最新，否则取快照。 */
    private String contractStatus;

    /** 快照值，永远返回，便于用户判断展示值是否滞后。 */
    private String contractStatusSnapshot;

    /** ACTIVE / ENDED / REMOVED。 */
    private String relationStatus;

    private String contractStartDate;

    private String contractEndDate;

    private String snapshotAt;

    private boolean latestStatusAvailable;

    private String latestUnavailableReason;

    public VendorContractVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getContractId() {
        return contractId;
    }

    public void setContractId(String contractId) {
        this.contractId = contractId;
    }

    public String getContractNo() {
        return contractNo;
    }

    public void setContractNo(String contractNo) {
        this.contractNo = contractNo;
    }

    public String getContractName() {
        return contractName;
    }

    public void setContractName(String contractName) {
        this.contractName = contractName;
    }

    public String getContractStatus() {
        return contractStatus;
    }

    public void setContractStatus(String contractStatus) {
        this.contractStatus = contractStatus;
    }

    public String getContractStatusSnapshot() {
        return contractStatusSnapshot;
    }

    public void setContractStatusSnapshot(String contractStatusSnapshot) {
        this.contractStatusSnapshot = contractStatusSnapshot;
    }

    public String getRelationStatus() {
        return relationStatus;
    }

    public void setRelationStatus(String relationStatus) {
        this.relationStatus = relationStatus;
    }

    public String getContractStartDate() {
        return contractStartDate;
    }

    public void setContractStartDate(String contractStartDate) {
        this.contractStartDate = contractStartDate;
    }

    public String getContractEndDate() {
        return contractEndDate;
    }

    public void setContractEndDate(String contractEndDate) {
        this.contractEndDate = contractEndDate;
    }

    public String getSnapshotAt() {
        return snapshotAt;
    }

    public void setSnapshotAt(String snapshotAt) {
        this.snapshotAt = snapshotAt;
    }

    public boolean isLatestStatusAvailable() {
        return latestStatusAvailable;
    }

    public void setLatestStatusAvailable(boolean latestStatusAvailable) {
        this.latestStatusAvailable = latestStatusAvailable;
    }

    public String getLatestUnavailableReason() {
        return latestUnavailableReason;
    }

    public void setLatestUnavailableReason(String latestUnavailableReason) {
        this.latestUnavailableReason = latestUnavailableReason;
    }
}
