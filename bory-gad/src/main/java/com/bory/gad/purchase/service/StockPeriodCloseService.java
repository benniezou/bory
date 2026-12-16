package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockPeriodCloseActionRequest;
import com.bory.gad.purchase.dto.StockPeriodCloseGenerateRequest;
import com.bory.gad.purchase.dto.StockPeriodCloseQuery;
import com.bory.gad.purchase.vo.StockPeriodCloseVO;

import java.util.List;

/** 库存月结服务（GAD-02.2.7）。 */
public interface StockPeriodCloseService {

    IPage<StockPeriodCloseVO> page(StockPeriodCloseQuery query);

    StockPeriodCloseVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    /** 生成期间月结快照：按期间聚合流水并倒推期初，返回月结记录ID。 */
    String generate(StockPeriodCloseGenerateRequest request, String rawKey);

    void startCheck(Long companyId, Long id, String rawKey);

    void closePeriod(Long companyId, Long id, String rawKey);

    void reopen(Long companyId, Long id, StockPeriodCloseActionRequest request, String rawKey);
}
