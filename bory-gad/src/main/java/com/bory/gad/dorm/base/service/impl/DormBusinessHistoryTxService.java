package com.bory.gad.dorm.base.service.impl;

import com.bory.gad.dorm.base.domain.DormBusinessHistory;
import com.bory.gad.dorm.base.mapper.DormBusinessHistoryMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 宿舍业务历史写事务（只追加）。 */
@Service
public class DormBusinessHistoryTxService {

    private final DormBusinessHistoryMapper historyMapper;

    public DormBusinessHistoryTxService(DormBusinessHistoryMapper historyMapper) {
        this.historyMapper = historyMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createHistory(DormBusinessHistory history) {
        LocalDateTime now = LocalDateTime.now();
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);
        return history.getId();
    }
}
