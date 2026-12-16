package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.StockWarningActionRequest;
import com.bory.gad.purchase.dto.StockWarningQuery;
import com.bory.gad.purchase.vo.StockWarningVO;

import java.util.List;

/** 安全库存与补货预警服务（GAD-02.2.7）。 */
public interface StockWarningService {

    IPage<StockWarningVO> page(StockWarningQuery query);

    StockWarningVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    /** 按物品的 min/safety/max 阈值评估当前库存，返回本次触发或刷新的预警条数。 */
    int evaluate(Long companyId, String rawKey);

    void acknowledge(Long companyId, Long id, String rawKey);

    void process(Long companyId, Long id, StockWarningActionRequest request, String rawKey);

    void close(Long companyId, Long id, StockWarningActionRequest request, String rawKey);

    void ignore(Long companyId, Long id, StockWarningActionRequest request, String rawKey);

    void reopen(Long companyId, Long id, StockWarningActionRequest request, String rawKey);
}
