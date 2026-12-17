package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenBusinessHistoryQuery;
import com.bory.gad.canteen.base.vo.CanteenBusinessHistoryVO;

/** 餐厅业务变更历史服务（只追加、不修改、不删除）。 */
public interface ICanteenBusinessHistoryService {

    void record(Long companyId, String businessType, Long businessId, String changeType,
                String beforeSnapshotJson, String afterSnapshotJson, String changeReason,
                Long operatorId);

    IPage<CanteenBusinessHistoryVO> page(CanteenBusinessHistoryQuery query);

    CanteenBusinessHistoryVO detail(Long companyId, Long id);
}
