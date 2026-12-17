package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormBusinessHistoryQuery;
import com.bory.gad.dorm.base.vo.DormBusinessHistoryVO;

/**
 * 宿舍业务历史服务（gad_dormitory_business_history，只追加不修改不删除）。
 *
 * <p>供 6B–6E 子批次（入住申请/分配/调宿/退宿/账单/维修/巡检）在同一事务内记录业务快照。
 */
public interface IDormBusinessHistoryService {

    /**
     * 追加一条业务历史。
     *
     * @param businessType        APPLICATION/ALLOCATION/TRANSFER/CHECKOUT/BILL/MAINTENANCE/INSPECTION
     * @param changeType          CREATE/UPDATE/STATUS_CHANGE/CONFIRM/CANCEL/COMPLETE
     * @param afterSnapshotJson   变更后快照 JSON（非空）
     */
    void record(Long companyId, String businessType, Long businessId, String changeType,
                String beforeSnapshotJson, String afterSnapshotJson, String changeReason, Long operatorId);

    IPage<DormBusinessHistoryVO> page(DormBusinessHistoryQuery query);

    DormBusinessHistoryVO detail(Long companyId, Long id);
}
