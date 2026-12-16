package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.BelongingCheckRequest;
import com.bory.gad.visitor.dto.BelongingQuery;
import com.bory.gad.visitor.dto.BelongingRequest;
import com.bory.gad.visitor.vo.BelongingVO;

/** 访客携带物品登记与出入核对（GAD-05 05.9）。 */
public interface VisitorBelongingService {

    IPage<BelongingVO> page(BelongingQuery query);

    BelongingVO detail(Long companyId, Long id);

    Long create(BelongingRequest request, String idempotencyKey);

    void approve(Long companyId, Long id, Integer version, String result, String remark);

    void check(Long id, BelongingCheckRequest request);
}
