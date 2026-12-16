package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.PurchaseOrderLinkQuery;
import com.bory.gad.purchase.dto.PurchaseOrderLinkUpsertRequest;
import com.bory.gad.purchase.vo.PurchaseOrderLinkVO;

/** 采购申请行与采购订单行关联服务（GAD-02.2.7）。 */
public interface PurchaseOrderLinkService {

    IPage<PurchaseOrderLinkVO> page(PurchaseOrderLinkQuery query);

    PurchaseOrderLinkVO detail(Long companyId, Long id);

    String create(PurchaseOrderLinkUpsertRequest request, String rawKey);

    void remove(Long companyId, Long id, String rawKey);
}
