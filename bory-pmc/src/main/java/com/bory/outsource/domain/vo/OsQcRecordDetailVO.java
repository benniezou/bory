package com.bory.outsource.domain.vo;

import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;

/**
 * 委外质检记录聚合详情：质检记录 + 收货单 + 收货明细 + 订单行。
 * <p>判定入口与追溯展示共用；订单明细提供单价/税率等费用口径快照。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsQcRecordDetailVO
{
    /** 质检记录 */
    private OsQcRecord record;

    /** 收货单主档 */
    private OsReceipt receipt;

    /** 收货明细 */
    private OsReceiptDetail receiptDetail;

    /** 订单明细行 */
    private OsOrderDetail orderDetail;

    public OsQcRecord getRecord()
    {
        return record;
    }

    public void setRecord(OsQcRecord record)
    {
        this.record = record;
    }

    public OsReceipt getReceipt()
    {
        return receipt;
    }

    public void setReceipt(OsReceipt receipt)
    {
        this.receipt = receipt;
    }

    public OsReceiptDetail getReceiptDetail()
    {
        return receiptDetail;
    }

    public void setReceiptDetail(OsReceiptDetail receiptDetail)
    {
        this.receiptDetail = receiptDetail;
    }

    public OsOrderDetail getOrderDetail()
    {
        return orderDetail;
    }

    public void setOrderDetail(OsOrderDetail orderDetail)
    {
        this.orderDetail = orderDetail;
    }
}
