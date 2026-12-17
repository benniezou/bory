package com.bory.gad.canteen.base.service.impl;

import com.bory.gad.canteen.base.domain.CanteenBusinessHistory;
import com.bory.gad.canteen.base.mapper.CanteenBusinessHistoryMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅业务变更历史写事务（只追加）。 */
@Service
public class CanteenBusinessHistoryTxService {

    private final CanteenBusinessHistoryMapper historyMapper;

    public CanteenBusinessHistoryTxService(CanteenBusinessHistoryMapper historyMapper) {
        this.historyMapper = historyMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createHistory(CanteenBusinessHistory history) {
        LocalDateTime now = LocalDateTime.now();
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);
        return history.getId();
    }
}
