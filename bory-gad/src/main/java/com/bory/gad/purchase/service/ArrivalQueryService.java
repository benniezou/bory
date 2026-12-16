package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.ArrivalQuery;
import com.bory.gad.purchase.vo.ArrivalVO;

import java.util.List;

/** 到货登记读侧（GAD-02.1.6 §7）。 */
public interface ArrivalQueryService {

    IPage<ArrivalVO> page(ArrivalQuery query);

    ArrivalVO detail(Long companyId, Long id);

    /** 服务端计算的可用动作，前端按钮唯一来源。 */
    List<String> availableActions(Long companyId, Long id);

    /** 可按到货登记发起验收的候选（状态 REGISTERED/PARTIAL_ACCEPTED 且仍有未验量）。 */
    List<ArrivalVO> acceptanceCandidates(Long companyId, Long taskId, int limit);
}
