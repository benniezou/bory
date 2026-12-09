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
 * 库存盘点单主档，对应数据库表 inv_count
 * <p>
 * 支持整仓盘点与按库区盘点、明盘与盲盘。创建时按范围快照账面余额生成明细，
 * 录入实盘后过账按行差异写盘盈 COUNT_GAIN / 盘亏 COUNT_LOSS 流水。
 * 状态机：草稿 → 盘点中 → 已过账 / 已作废。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_count")
public class InventoryCount extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 盘点单号：编码中心 STOCK_COUNT 发号 */
    private String countNo;

    /** 盘点范围：WAREHOUSE整仓 / ZONE按库区 */
    private String countScope;

    /** 是否盲盘：0明盘 1盲盘（隐藏账面数） */
    private Integer isBlind;

    /** 盘点仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 仓库名称快照 */
    private String warehouseName;

    /** 盘点库区ID（按库区盘点时必填） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    /** 库区名称快照 */
    private String zoneName;

    /** 盘点基准日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate countDate;

    /** 状态：字典 erp_inv_count_status（DRAFT/COUNTING/POSTED/CANCELLED） */
    private String status;

    /** 盘盈数量合计 */
    private BigDecimal totalGainQty;

    /** 盘亏数量合计 */
    private BigDecimal totalLossQty;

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

    /** 盘点明细行，非数据库字段 */
    @TableField(exist = false)
    private List<InventoryCountItem> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCountNo() { return countNo; }
    public void setCountNo(String countNo) { this.countNo = countNo; }

    public String getCountScope() { return countScope; }
    public void setCountScope(String countScope) { this.countScope = countScope; }

    public Integer getIsBlind() { return isBlind; }
    public void setIsBlind(Integer isBlind) { this.isBlind = isBlind; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public String getZoneName() { return zoneName; }
    public void setZoneName(String zoneName) { this.zoneName = zoneName; }

    public LocalDate getCountDate() { return countDate; }
    public void setCountDate(LocalDate countDate) { this.countDate = countDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getTotalGainQty() { return totalGainQty; }
    public void setTotalGainQty(BigDecimal totalGainQty) { this.totalGainQty = totalGainQty; }

    public BigDecimal getTotalLossQty() { return totalLossQty; }
    public void setTotalLossQty(BigDecimal totalLossQty) { this.totalLossQty = totalLossQty; }

    public String getPostedBy() { return postedBy; }
    public void setPostedBy(String postedBy) { this.postedBy = postedBy; }

    public LocalDateTime getPostedTime() { return postedTime; }
    public void setPostedTime(LocalDateTime postedTime) { this.postedTime = postedTime; }

    public String getPostRequestId() { return postRequestId; }
    public void setPostRequestId(String postRequestId) { this.postRequestId = postRequestId; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<InventoryCountItem> getItems() { return items; }
    public void setItems(List<InventoryCountItem> items) { this.items = items; }
}
