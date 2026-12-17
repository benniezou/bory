package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormMasterHistoryQuery;
import com.bory.gad.dorm.base.vo.DormMasterHistoryVO;

/**
 * 宿舍档案变更历史服务（gad_dormitory_master_history，只追加不修改不删除）。
 *
 * <p>供 6A 各档案服务及 6B–6E 子批次在同一事务内追加档案变更快照。
 */
public interface IDormMasterHistoryService {

    /**
     * 追加一条档案变更历史。
     *
     * @param objectType          BUILDING/FLOOR/ROOM/BED/FACILITY
     * @param changeType          CREATE/UPDATE/STATUS_CHANGE/MOVE/CLOSE
     * @param afterSnapshotJson   变更后快照 JSON（非空）
     */
    void record(Long companyId, String objectType, Long objectId, String changeType,
                String beforeSnapshotJson, String afterSnapshotJson, String changeReason, Long operatorId);

    IPage<DormMasterHistoryVO> page(DormMasterHistoryQuery query);

    DormMasterHistoryVO detail(Long companyId, Long id);
}
