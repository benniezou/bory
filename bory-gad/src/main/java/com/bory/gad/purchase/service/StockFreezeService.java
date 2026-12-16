package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockFreezeQuery;
import com.bory.gad.purchase.dto.StockFreezeUpsertRequest;
import com.bory.gad.purchase.vo.StockFreezeVO;

import java.util.List;

/** 库存冻结/解冻服务（GAD-02.2.6）。 */
public interface StockFreezeService {

    IPage<StockFreezeVO> page(StockFreezeQuery query);

    StockFreezeVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    String create(StockFreezeUpsertRequest request, String rawKey);

    void release(Long companyId, Long id, String reason, String rawKey);

    void cancel(Long companyId, Long id, String reason, String rawKey);
}
