package com.bory.inventory.domain;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 入库单主档，对应数据库表 inv_receipt
 * <p>
 * 只承接生产入库、退料入库、其他入库三类。采购入库由 bory-purchase 的采购收货单
 * 直接调用台账服务写入，不在本表产生单据，避免订单已收数量出现两个写入口。
 * 状态机：草稿 → 待审核 → 已审核 → 已过账；已过账不可作废（需走冲销）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_receipt")
public class StockReceipt extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 入库单号：编码中心 STOCK_RECEIPT 发号 */
    private String receiptNo;

    /** 入库类型：字典 erp_inv_receipt_type（PRODUCTION/RETURN/OTHER） */
    @NotBlank(message = "入库类型不能为空")
    private String receiptType;

    /** 来源单据类型 */
    private String sourceDocType;

    /** 来源单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceDocId;

    /** 来源单据号 */
    private String sourceDocNo;

    /** 供应商ID（退料入库可为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 入库仓库ID（site.id，usage=WAREHOUSE） */
    @NotNull(message = "入库仓库不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 仓库名称快照 */
    private String warehouseName;

    /** 入库日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receiptDate;

    /** 经手人 */
    private String handlerName;

    /** 单据状态：字典 erp_inv_doc_status（DRAFT/PENDING_AUDIT/AUDITED/POSTED/CANCELLED） */
    private String docStatus;

    /** 总入库数量（基本单位） */
    private BigDecimal totalQty;

    /** 过账人 */
    private String postedBy;

    /** 过账时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime postedTime;

    /** 过账幂等请求号 */
    private String postRequestId;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 入库明细行，非数据库字段 */
    @NotEmpty(message = "入库明细不能为空")
    @TableField(exist = false)
    private List<StockReceiptItem> items;

    /** 查询条件：入库日期起（非数据库字段） */
    @TableField(exist = false)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 查询条件：入库日期止（非数据库字段） */
    @TableField(exist = false)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /** 查询条件：过账状态 POSTED / UNPOSTED（非数据库字段） */
    @TableField(exist = false)
    private String postStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }

    public String getReceiptType() { return receiptType; }
    public void setReceiptType(String receiptType) { this.receiptType = receiptType; }

    public String getSourceDocType() { return sourceDocType; }
    public void setSourceDocType(String sourceDocType) { this.sourceDocType = sourceDocType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }

    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }

    public String getHandlerName() { return handlerName; }
    public void setHandlerName(String handlerName) { this.handlerName = handlerName; }

    public String getDocStatus() { return docStatus; }
    public void setDocStatus(String docStatus) { this.docStatus = docStatus; }

    public BigDecimal getTotalQty() { return totalQty; }
    public void setTotalQty(BigDecimal totalQty) { this.totalQty = totalQty; }

    public String getPostedBy() { return postedBy; }
    public void setPostedBy(String postedBy) { this.postedBy = postedBy; }

    public LocalDateTime getPostedTime() { return postedTime; }
    public void setPostedTime(LocalDateTime postedTime) { this.postedTime = postedTime; }

    public String getPostRequestId() { return postRequestId; }
    public void setPostRequestId(String postRequestId) { this.postRequestId = postRequestId; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<StockReceiptItem> getItems() { return items; }
    public void setItems(List<StockReceiptItem> items) { this.items = items; }

    public LocalDate getBeginDate() { return beginDate; }
    public void setBeginDate(LocalDate beginDate) { this.beginDate = beginDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getPostStatus() { return postStatus; }
    public void setPostStatus(String postStatus) { this.postStatus = postStatus; }
}
