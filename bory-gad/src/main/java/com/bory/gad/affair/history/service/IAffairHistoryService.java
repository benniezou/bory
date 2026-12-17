package com.bory.gad.affair.history.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.history.dto.AffairHistoryQuery;
import com.bory.gad.affair.history.vo.AffairHistoryVO;

/** 行政事务业务历史服务（gad_admin_affair_history）。 */
public interface IAffairHistoryService {

    /**
     * 追加一条业务历史（只追加，不修改、不删除）。
     *
     * <p>供各业务域在写事务成功后尽力调用，历史落库失败不阻断主流程。
     */
    Long record(Long companyId, String businessType, Long businessId, String changeType,
                String beforeSnapshotJson, String afterSnapshotJson, String changeReason, Long operatorId);

    IPage<AffairHistoryVO> page(AffairHistoryQuery query);

    AffairHistoryVO detail(Long companyId, Long id);
}
