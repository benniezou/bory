package com.bory.qc.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验批与库存余额桥接，对应数据库表 quality_insp_stock_link
 * <p>
 * 一个检验批可覆盖多条 IQC_PENDING 余额行（同物料同批次多库位）。
 * stock_id 指向 inv_balance.id，判定放行/冻结时按此定位源余额行，
 * 并把已放行/已判不合格/已冻结数量回写到本表。
 * 本表无 del_flag：桥接记录随检验批生命周期存在，不做逻辑删除。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("quality_insp_stock_link")
public class QcInspStockLink extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** QC检验批ID（quality_insp_lot.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspId;

    /** 仓库库存余额ID（inv_balance.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long stockId;

    /** 仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseId;

    /** 库位ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationId;

    /** 仓库批次ID（inv_lot.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inventoryLotId;

    /** 初始关联待检数量 */
    private BigDecimal qtySource;

    /** 已放行转合格数量 */
    private BigDecimal qtyReleased;

    /** 已判不合格数量 */
    private BigDecimal qtyRejected;

    /** 已冻结隔离数量 */
    private BigDecimal qtyHold;

    /** 处理状态：PENDING/PARTIAL/COMPLETED */
    private String status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getInspId() { return inspId; }
    public void setInspId(Long inspId) { this.inspId = inspId; }

    public Long getStockId() { return stockId; }
    public void setStockId(Long stockId) { this.stockId = stockId; }

    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }

    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }

    public Long getInventoryLotId() { return inventoryLotId; }
    public void setInventoryLotId(Long inventoryLotId) { this.inventoryLotId = inventoryLotId; }

    public BigDecimal getQtySource() { return qtySource; }
    public void setQtySource(BigDecimal qtySource) { this.qtySource = qtySource; }

    public BigDecimal getQtyReleased() { return qtyReleased; }
    public void setQtyReleased(BigDecimal qtyReleased) { this.qtyReleased = qtyReleased; }

    public BigDecimal getQtyRejected() { return qtyRejected; }
    public void setQtyRejected(BigDecimal qtyRejected) { this.qtyRejected = qtyRejected; }

    public BigDecimal getQtyHold() { return qtyHold; }
    public void setQtyHold(BigDecimal qtyHold) { this.qtyHold = qtyHold; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
