package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockTransferQuery;
import com.bory.gad.purchase.dto.StockTransferReceiveRequest;
import com.bory.gad.purchase.dto.StockTransferUpsertRequest;
import com.bory.gad.purchase.vo.StockTransferVO;

import java.util.List;

/** 库存调拨单服务（GAD-02.2.4）。 */
public interface StockTransferService {

    IPage<StockTransferVO> page(StockTransferQuery query);

    StockTransferVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    String create(StockTransferUpsertRequest request, String rawKey);

    void update(StockTransferUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void approve(Long companyId, Long id, String comment, String rawKey);

    void reject(Long companyId, Long id, String reason, String rawKey);

    void ship(Long companyId, Long id, String rawKey);

    void receive(Long companyId, Long id, StockTransferReceiveRequest request, String rawKey);

    void cancel(Long companyId, Long id, String reason, String rawKey);

    void remove(Long companyId, Long id, String rawKey);
}
