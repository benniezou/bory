package com.bory.fms.ar.service;

import java.util.List;
import com.bory.fms.ar.domain.ArWriteoff;
import com.bory.fms.ar.domain.dto.ArWriteoffRequest;

/** 应收核销服务：收款 ↔ 发票逐笔核销/反核销；不生成 GL 凭证，只维护两边余额列 */
public interface IArWriteoffService
{
    /** 核销：0 < 金额 ≤ min(发票未收, 收款未核销)，返回核销记录ID */
    Long writeOff(ArWriteoffRequest request);

    /** 反核销：只接受 ACTIVE 行，置 REVERSED 并回滚两边余额 */
    void reverse(Long id, String reason);

    /** 发票侧核销历史（含收款单号/日期），按时间倒序 */
    List<ArWriteoff> selectByInvoiceId(Long invoiceId);

    /** 收款侧核销历史（含发票号/日期），按时间倒序 */
    List<ArWriteoff> selectByReceiptId(Long receiptId);
}
