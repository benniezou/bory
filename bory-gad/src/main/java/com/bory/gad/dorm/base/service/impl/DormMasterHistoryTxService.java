package com.bory.gad.dorm.base.service.impl;

import com.bory.gad.dorm.base.domain.DormMasterHistory;
import com.bory.gad.dorm.base.mapper.DormMasterHistoryMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 宿舍档案变更历史写事务（只追加）。 */
@Service
public class DormMasterHistoryTxService {

    private final DormMasterHistoryMapper historyMapper;

    public DormMasterHistoryTxService(DormMasterHistoryMapper historyMapper) {
        this.historyMapper = historyMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createHistory(DormMasterHistory history) {
        LocalDateTime now = LocalDateTime.now();
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);
        return history.getId();
    }
}
