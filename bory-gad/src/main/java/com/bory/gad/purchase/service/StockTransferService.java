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

    StockTransferVO detail( Long id);

    List<String> availableActions( Long id);

    String create(StockTransferUpsertRequest request, String rawKey);

    void update(StockTransferUpsertRequest request, String rawKey);

    void submit( Long id, String rawKey);

    void approve( Long id, String comment, String rawKey);

    void reject( Long id, String reason, String rawKey);

    void ship( Long id, String rawKey);

    void receive( Long id, StockTransferReceiveRequest request, String rawKey);

    void cancel( Long id, String reason, String rawKey);

    void remove( Long id, String rawKey);
}
