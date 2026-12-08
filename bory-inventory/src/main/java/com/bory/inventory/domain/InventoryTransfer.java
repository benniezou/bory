package com.bory.inventory.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 库存调拨单主档，对应数据库表 inv_transfer
 * <p>
 * 跨仓调拨与同仓移库共用一张表。过账在同一事务内完成调出 OUT 与调入 IN，
 * 调出余额不足整单回滚；状态机：草稿 → 已完成 / 已作废。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_transfer")
public class InventoryTransfer extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 调拨单号：编码中心 STOCK_TRANSFER 发号 */
    private String transferNo;

    /** 调拨类型：字典 erp_inv_transfer_type（INTER_WAREHOUSE/INTRA_WAREHOUSE） */
    private String transferType;

    /** 调出仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fromWarehouseSiteId;

    /** 调出仓库名称快照 */
    private String fromWarehouseName;

    /** 调入仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long toWarehouseSiteId;

    /** 调入仓库名称快照 */
    private String toWarehouseName;

    /** 调拨日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate transferDate;

    /** 经手人 */
    private String handlerName;

    /** 状态：字典 erp_inv_transfer_status（DRAFT/COMPLETED/CANCELLED） */
    private String status;

    /** 总调拨数量（基本单位） */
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

    /** 调拨明细行，非数据库字段 */
    @TableField(exist = false)
    private List<InventoryTransferItem> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTransferNo() { return transferNo; }
    public void setTransferNo(String transferNo) { this.transferNo = transferNo; }

    public String getTransferType() { return transferType; }
    public void setTransferType(String transferType) { this.transferType = transferType; }

    public Long getFromWarehouseSiteId() { return fromWarehouseSiteId; }
    public void setFromWarehouseSiteId(Long fromWarehouseSiteId) { this.fromWarehouseSiteId = fromWarehouseSiteId; }

    public String getFromWarehouseName() { return fromWarehouseName; }
    public void setFromWarehouseName(String fromWarehouseName) { this.fromWarehouseName = fromWarehouseName; }

    public Long getToWarehouseSiteId() { return toWarehouseSiteId; }
    public void setToWarehouseSiteId(Long toWarehouseSiteId) { this.toWarehouseSiteId = toWarehouseSiteId; }

    public String getToWarehouseName() { return toWarehouseName; }
    public void setToWarehouseName(String toWarehouseName) { this.toWarehouseName = toWarehouseName; }

    public LocalDate getTransferDate() { return transferDate; }
    public void setTransferDate(LocalDate transferDate) { this.transferDate = transferDate; }

    public String getHandlerName() { return handlerName; }
    public void setHandlerName(String handlerName) { this.handlerName = handlerName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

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

    public List<InventoryTransferItem> getItems() { return items; }
    public void setItems(List<InventoryTransferItem> items) { this.items = items; }
}
