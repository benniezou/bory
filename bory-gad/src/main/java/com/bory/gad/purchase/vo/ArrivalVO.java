package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 到货登记出参（GAD-02.1.6 §7）。
 *
 * <p>{@code availableActions} 由服务端按状态机 + 当前登录人计算，前端只渲染返回的动作，
 * 不自行推断按钮显隐（02.5.3.2.4 原则 P3）。
 */
public class ArrivalVO {

    private String id;

    private String companyId;

    private String arrivalNo;

    private String arrivalDate;

    private String taskId;

    private String executionId;

    private String requestId;

    private String supplierId;

    private String supplierName;

    private String receiverId;

    private String receiverDeptId;

    private String deliveryLocationId;

    private String deliveryAddress;

    private String status;

    private String arrivedQtyTotal;

    private String attachmentRefs;

    private String remark;

    /** 已进入验收的合格量（明细汇总，只读展示） */
    private String acceptedQtyTotal;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<ArrivalItemVO> items;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getArrivalNo() { return arrivalNo; }
    public void setArrivalNo(String arrivalNo) { this.arrivalNo = arrivalNo; }
    public String getArrivalDate() { return arrivalDate; }
    public void setArrivalDate(String arrivalDate) { this.arrivalDate = arrivalDate; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getReceiverId() { return receiverId; }
    public void setReceiverId(String receiverId) { this.receiverId = receiverId; }
    public String getReceiverDeptId() { return receiverDeptId; }
    public void setReceiverDeptId(String receiverDeptId) { this.receiverDeptId = receiverDeptId; }
    public String getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(String deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getArrivedQtyTotal() { return arrivedQtyTotal; }
    public void setArrivedQtyTotal(String arrivedQtyTotal) { this.arrivedQtyTotal = arrivedQtyTotal; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getAcceptedQtyTotal() { return acceptedQtyTotal; }
    public void setAcceptedQtyTotal(String acceptedQtyTotal) { this.acceptedQtyTotal = acceptedQtyTotal; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<ArrivalItemVO> getItems() { return items; }
    public void setItems(List<ArrivalItemVO> items) { this.items = items; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
