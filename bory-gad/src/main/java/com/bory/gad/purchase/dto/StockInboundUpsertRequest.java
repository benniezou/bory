package com.bory.gad.purchase.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 入库单创建/草稿重建请求（GAD-02.1.7 §5）。
 *
 * <p>来源只接受<b>验收已通过</b>的验收单（02.5.3.2.5 C-218）：服务端在创建与确认两处
 * 都重新校验 {@code gad_receipt.status}，前端传什么都不能绕过。
 * 入库单号、总数量、库存单位与换算系数、单位成本、库位、批次一律由服务端按验收明细推导。
 */
public class StockInboundUpsertRequest {

    private Long id;

    private Long companyId;

    /** 乐观锁版本（草稿重建时必填） */
    private Integer version;

    /** 来源验收单ID（必填） */
    private Long receiptId;

    /** 入库时间 yyyy-MM-dd HH:mm:ss / yyyy-MM-dd，缺省当前时间 */
    private String inboundDate;

    private String remark;

    /** 入库行（可空=整单全量入库） */
    private List<Line> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }
    public String getInboundDate() { return inboundDate; }
    public void setInboundDate(String inboundDate) { this.inboundDate = inboundDate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    /** 入库行：只允许指定验收明细与数量，其余字段服务端回填。 */
    public static class Line {

        /** 验收明细ID（必填） */
        private Long receiptLineId;

        /** 本次入库数量，须 ≤ 合格量 − 已入库量 */
        private BigDecimal inboundQty;

        public Long getReceiptLineId() { return receiptLineId; }
        public void setReceiptLineId(Long receiptLineId) { this.receiptLineId = receiptLineId; }
        public BigDecimal getInboundQty() { return inboundQty; }
        public void setInboundQty(BigDecimal inboundQty) { this.inboundQty = inboundQty; }
    }
}
