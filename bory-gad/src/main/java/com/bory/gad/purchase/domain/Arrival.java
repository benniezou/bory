package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 到货登记（表 gad_arrival，GAD-02.1.6 §4 / 02.5.3.2.4 D01）。
 *
 * <p>到货登记与验收是<b>两个独立事实</b>：到货只写实到数量与签收凭证，
 * 不改库存、不判定合格与否（02.5.3.2.4 §5「到货登记：无流水」）。
 *
 * <p>状态取值以库为准（{@code gad_arrival.status} 注释）：
 * REGISTERED / PARTIAL_ACCEPTED / ACCEPTED / REJECTED / CANCELLED。
 * 设计稿 02.5.2.4 的 DRAFT 态在本批表结构里不存在——到货是「登记即成事实」，
 * 录错走 CANCELLED 作废重录，不留可覆盖的草稿（02.1.6 §4.2）。
 */
@TableName("gad_arrival")
public class Arrival implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_REGISTERED = "REGISTERED";

    public static final String STATUS_PARTIAL_ACCEPTED = "PARTIAL_ACCEPTED";

    public static final String STATUS_ACCEPTED = "ACCEPTED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_ARRIVAL";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("arrival_no")
    private String arrivalNo;

    @TableField("arrival_date")
    private LocalDateTime arrivalDate;

    @TableField("task_id")
    private Long taskId;

    @TableField("execution_id")
    private Long executionId;

    @TableField("request_id")
    private Long requestId;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_name_snapshot")
    private String supplierNameSnapshot;

    @TableField("receiver_id")
    private Long receiverId;

    @TableField("receiver_dept_id")
    private Long receiverDeptId;

    @TableField("delivery_location_id")
    private Long deliveryLocationId;

    @TableField("delivery_address_snapshot")
    private String deliveryAddressSnapshot;

    @TableField("status")
    private String status;

    @TableField("arrived_qty_total")
    private BigDecimal arrivedQtyTotal;

    @TableField("attachment_refs")
    private String attachmentRefs;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getArrivalNo() { return arrivalNo; }
    public void setArrivalNo(String arrivalNo) { this.arrivalNo = arrivalNo; }
    public LocalDateTime getArrivalDate() { return arrivalDate; }
    public void setArrivalDate(LocalDateTime arrivalDate) { this.arrivalDate = arrivalDate; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierNameSnapshot() { return supplierNameSnapshot; }
    public void setSupplierNameSnapshot(String supplierNameSnapshot) { this.supplierNameSnapshot = supplierNameSnapshot; }
    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }
    public Long getReceiverDeptId() { return receiverDeptId; }
    public void setReceiverDeptId(Long receiverDeptId) { this.receiverDeptId = receiverDeptId; }
    public Long getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(Long deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) { this.deliveryAddressSnapshot = deliveryAddressSnapshot; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getArrivedQtyTotal() { return arrivedQtyTotal; }
    public void setArrivedQtyTotal(BigDecimal arrivedQtyTotal) { this.arrivedQtyTotal = arrivedQtyTotal; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
