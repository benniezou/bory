package com.bory.gad.purchase.dto;

import java.util.List;

/**
 * 到货登记新增/修改请求（GAD-02.1.6 §4）。
 *
 * <p>单号、状态、收货人、公司、数量合计均由服务端生成，不接受前端传值；
 * 明细整组覆盖只允许在 REGISTERED 且尚未被验收引用时进行。
 */
public class ArrivalUpsertRequest {

    private Long id;

    private Long companyId;

    /** 乐观锁版本（修改时必填） */
    private Integer version;

    /** 采购任务ID（可省略，服务端按执行单推导；显式传值且与执行单不符时报错） */
    private Long taskId;

    /** 采购执行单ID（必填，到货依附执行事实） */
    private Long executionId;

    /** 到货时间 yyyy-MM-dd HH:mm:ss / yyyy-MM-dd，缺省取当前时间 */
    private String arrivalDate;

    private Long receiverDeptId;

    private Long deliveryLocationId;

    private String deliveryAddressSnapshot;

    /** 照片/送货单附件引用（JSON 数组字符串） */
    private String attachmentRefs;

    private String remark;

    private List<ArrivalItemInput> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public String getArrivalDate() { return arrivalDate; }
    public void setArrivalDate(String arrivalDate) { this.arrivalDate = arrivalDate; }
    public Long getReceiverDeptId() { return receiverDeptId; }
    public void setReceiverDeptId(Long receiverDeptId) { this.receiverDeptId = receiverDeptId; }
    public Long getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(Long deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) {
        this.deliveryAddressSnapshot = deliveryAddressSnapshot;
    }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<ArrivalItemInput> getItems() { return items; }
    public void setItems(List<ArrivalItemInput> items) { this.items = items; }
}
