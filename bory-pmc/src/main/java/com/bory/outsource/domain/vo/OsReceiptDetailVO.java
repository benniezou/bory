package com.bory.outsource.domain.vo;

import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;

import java.util.List;

/**
 * 委外收货单聚合详情：主档 + 明细 + 质检记录。
 * <p>明细按行号升序；质检记录按收货明细 ID 升序（与行序一致），前端据此建立行与判定入口的对应关系。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsReceiptDetailVO
{
    /** 收货单主档 */
    private OsReceipt receipt;

    /** 收货明细 */
    private List<OsReceiptDetail> details;

    /** 该收货单的质检记录 */
    private List<OsQcRecord> qcRecords;

    public OsReceipt getReceipt()
    {
        return receipt;
    }

    public void setReceipt(OsReceipt receipt)
    {
        this.receipt = receipt;
    }

    public List<OsReceiptDetail> getDetails()
    {
        return details;
    }

    public void setDetails(List<OsReceiptDetail> details)
    {
        this.details = details;
    }

    public List<OsQcRecord> getQcRecords()
    {
        return qcRecords;
    }

    public void setQcRecords(List<OsQcRecord> qcRecords)
    {
        this.qcRecords = qcRecords;
    }
}
