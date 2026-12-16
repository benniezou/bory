package com.bory.gad.purchase.dto;

import java.util.List;

/**
 * 验收单新增/修改请求（GAD-02.1.6 §6）。
 *
 * <p>验收与到货是两个独立事实：验收单只由到货登记派生，来源单据、供应商、任务/请购锚点
 * 全部由服务端按到货单反查，不接受前端传值；收货人/验收人取登录上下文。
 */
public class AcceptanceUpsertRequest {

    private Long id;

    private Long companyId;

    /** 乐观锁版本（修改时必填） */
    private Integer version;

    /** 来源到货登记ID（必填） */
    private Long arrivalId;

    /** 验收日期 yyyy-MM-dd HH:mm:ss / yyyy-MM-dd，缺省当前时间 */
    private String receiptDate;

    /** WAREHOUSE/DIRECT_DELIVERY/MIXED，缺省 WAREHOUSE */
    private String receiptType;

    private Long receiverDeptId;

    private String remark;

    private List<AcceptanceLineInput> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getArrivalId() { return arrivalId; }
    public void setArrivalId(Long arrivalId) { this.arrivalId = arrivalId; }
    public String getReceiptDate() { return receiptDate; }
    public void setReceiptDate(String receiptDate) { this.receiptDate = receiptDate; }
    public String getReceiptType() { return receiptType; }
    public void setReceiptType(String receiptType) { this.receiptType = receiptType; }
    public Long getReceiverDeptId() { return receiverDeptId; }
    public void setReceiverDeptId(Long receiverDeptId) { this.receiverDeptId = receiverDeptId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<AcceptanceLineInput> getLines() { return lines; }
    public void setLines(List<AcceptanceLineInput> lines) { this.lines = lines; }
}
