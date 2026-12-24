package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockScrapQuery;
import com.bory.gad.purchase.dto.StockScrapUpsertRequest;
import com.bory.gad.purchase.vo.StockScrapVO;

import java.util.List;

/** 库存报废服务（GAD-02.2.6）。 */
public interface StockScrapService {

    IPage<StockScrapVO> page(StockScrapQuery query);

    StockScrapVO detail( Long id);

    List<String> availableActions( Long id);

    String create(StockScrapUpsertRequest request, String rawKey);

    void update(StockScrapUpsertRequest request, String rawKey);

    void submit( Long id, String rawKey);

    void approve( Long id, String comment, String rawKey);

    void reject( Long id, String reason, String rawKey);

    void dispose( Long id, String rawKey);

    void cancel( Long id, String reason, String rawKey);

    void remove( Long id, String rawKey);
}
