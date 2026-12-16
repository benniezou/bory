package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockCountEntryRequest;
import com.bory.gad.purchase.dto.StockCountQuery;
import com.bory.gad.purchase.dto.StockCountRecountRequest;
import com.bory.gad.purchase.dto.StockCountReleaseRequest;
import com.bory.gad.purchase.dto.StockCountUpsertRequest;
import com.bory.gad.purchase.vo.StockCountVO;

import java.util.List;

/** 库存盘点单服务（GAD-02.2.5）。 */
public interface StockCountService {

    IPage<StockCountVO> page(StockCountQuery query);

    StockCountVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    String create(StockCountUpsertRequest request, String rawKey);

    void update(StockCountUpsertRequest request, String rawKey);

    void release(Long companyId, Long id, StockCountReleaseRequest request, String rawKey);

    void start(Long companyId, Long id, String rawKey);

    void entry(Long companyId, Long id, StockCountEntryRequest request, String rawKey);

    void recount(Long companyId, Long id, StockCountRecountRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void approve(Long companyId, Long id, String comment, String rawKey);

    void reject(Long companyId, Long id, String reason, String rawKey);

    void post(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, String reason, String rawKey);

    void remove(Long companyId, Long id, String rawKey);
}
