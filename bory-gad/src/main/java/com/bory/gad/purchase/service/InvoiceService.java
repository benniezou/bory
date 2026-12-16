package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.InvoiceQuery;
import com.bory.gad.purchase.dto.InvoiceUpsertRequest;
import com.bory.gad.purchase.vo.InvoiceRegisterVO;

/**
 * 发票登记（GAD-02.1.8 §7）。
 *
 * <p>去重键 (supplierId, invoiceNo, invoiceDate)：命中即拒绝并提示已有发票号；
 * 更正必须留痕（状态日志记发票号变更前后）。
 */
public interface InvoiceService {

    IPage<InvoiceRegisterVO> page(InvoiceQuery query);

    InvoiceRegisterVO detail(Long companyId, Long id);

    /** @return 新建发票登记主键 */
    String register(InvoiceUpsertRequest request, String idempotencyKey);

    /** 更正：金额 / 关联单据 / 附件可变，票号与开票日改动需说明并留痕。 */
    void update(InvoiceUpsertRequest request, String idempotencyKey);

    /** 作废（逻辑删除）：仅手工登记且未被结账批次引用的发票可作废。 */
    void remove(Long companyId, Long id, Integer version, String idempotencyKey);
}
