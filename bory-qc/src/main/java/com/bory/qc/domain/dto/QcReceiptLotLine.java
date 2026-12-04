package com.bory.qc.domain.dto;

import java.math.BigDecimal;

/**
 * 收货建批行：一条收货明细对应一个检验批
 * <p>
 * 只承载 QC 建批所需的快照字段，由 bory-purchase 从收货行、物料与地点树拼装，
 * bory-qc 不反向依赖 purchase。baselineId 为空表示免检，不建批；
 * 仓储信息为空表示该行未接入库存台账，同样不建批。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcReceiptLotLine
{
    /** 收货明细ID（quality_insp_lot.source_line_id） */
    private Long receiptItemId;

    /** 收货行号（写入 source_line_no 快照） */
    private Integer lineNo;

    /** 命中的检验基线ID（为空表示免检） */
    private Long baselineId;

    /** 物料ID */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 计量单位名称 */
    private String unit;

    /** 入库仓库ID（site.id，usage=WAREHOUSE） */
    private Long warehouseId;

    /** 仓库编码快照 */
    private String whCode;

    /** 库区ID（site.id，usage=ZONE） */
    private Long zoneSiteId;

    /** 入库库位ID（site.id，usage=BIN） */
    private Long locationId;

    /** 批次号（无批次传空） */
    private String lotNo;

    /** 报检数量（收货合格数量） */
    private BigDecimal qty;

    public Long getReceiptItemId() { return receiptItemId; }
    public void setReceiptItemId(Long receiptItemId) { this.receiptItemId = receiptItemId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getBaselineId() { return baselineId; }
    public void setBaselineId(Long baselineId) { this.baselineId = baselineId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }

    public String getWhCode() { return whCode; }
    public void setWhCode(String whCode) { this.whCode = whCode; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
}
