package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.AcceptanceQuery;
import com.bory.gad.purchase.vo.AcceptanceVO;

import java.util.List;

/** 验收单读侧（GAD-02.1.6 §6/§7）。 */
public interface AcceptanceQueryService {

    IPage<AcceptanceVO> page(AcceptanceQuery query);

    AcceptanceVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    /** 验收完结且可发起入库的验收单（status=ACCEPTED 且 inbound_status≠COMPLETED）。 */
    List<AcceptanceVO> inboundable(Long companyId, Long arrivalId, int limit);
}
