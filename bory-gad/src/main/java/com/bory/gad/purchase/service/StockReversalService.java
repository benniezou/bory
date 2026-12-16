package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockReversalQuery;
import com.bory.gad.purchase.dto.StockReversalUpsertRequest;
import com.bory.gad.purchase.vo.StockReversalVO;

import java.util.List;

/** 库存业务冲销服务（GAD-02.2.7）。 */
public interface StockReversalService {

    IPage<StockReversalVO> page(StockReversalQuery query);

    StockReversalVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    String create(StockReversalUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void approve(Long companyId, Long id, String comment, String rawKey);

    void reject(Long companyId, Long id, String reason, String rawKey);

    void post(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, String reason, String rawKey);
}
