package com.bory.inventory.domain;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 出库单主档，对应数据库表 inv_issue
 * <p>
 * 承接生产领料、销售出库、其他出库、维修备件四类。保存只落单据与明细，不动库存；
 * 过账时经 IInventoryPostingService.postOutbound 扣减余额并写台账。
 * 状态机：草稿 → 已过账 / 已作废；已过账不可作废（需冲销）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_issue")
public class InventoryIssue extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 出库单号：编码中心 STOCK_ISSUE 发号 */
    private String issueNo;

    /** 出库类型：字典 erp_inv_issue_type（PRODUCTION_PICK/SALES_OUT/OTHER/REPAIR_PART） */
    @NotBlank(message = "出库类型不能为空")
    private String issueType;

    /** 来源单据类型 */
    private String sourceDocType;

    /** 来源单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceDocId;

    /** 来源单据号 */
    private String sourceDocNo;

    /** 领用部门/客户名称 */
    private String receivingDept;

    /** 出库仓库ID（site.id，usage=WAREHOUSE） */
    @NotNull(message = "出库仓库不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 仓库名称快照 */
    private String warehouseName;

    /** 出库日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate issueDate;

    /** 经手人/领料人 */
    private String handlerName;

    /** 单据状态：字典 erp_inv_doc_status（DRAFT/POSTED/CANCELLED） */
    private String docStatus;

    /** 总出库数量（基本单位） */
    private BigDecimal totalQty;

    /** 过账人 */
    private String postedBy;

    /** 过账时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime postedTime;

    /** 过账幂等请求号 */
    private String postRequestId;

    /** 客户端请求号：非空时作为创建幂等键，重试返回首次生成的出库单 */
    private String requestId;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 出库明细行，非数据库字段 */
    @NotEmpty(message = "出库明细不能为空")
    @TableField(exist = false)
    private List<InventoryIssueItem> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }

    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }

    public String getSourceDocType() { return sourceDocType; }
    public void setSourceDocType(String sourceDocType) { this.sourceDocType = sourceDocType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public String getReceivingDept() { return receivingDept; }
    public void setReceivingDept(String receivingDept) { this.receivingDept = receivingDept; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }

    public LocalDate getIssueDate() { return issueDate; }
    public void setIssueDate(LocalDate issueDate) { this.issueDate = issueDate; }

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

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<InventoryIssueItem> getItems() { return items; }
    public void setItems(List<InventoryIssueItem> items) { this.items = items; }
}
