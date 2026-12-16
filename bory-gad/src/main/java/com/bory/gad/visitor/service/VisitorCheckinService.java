package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorCheckinQuery;
import com.bory.gad.visitor.dto.VisitorCheckinRequest;
import com.bory.gad.visitor.dto.VisitorCheckinUpdateRequest;
import com.bory.gad.visitor.vo.VisitorCheckinVO;

/** 05.6 入访登记。 */
public interface VisitorCheckinService {

    IPage<VisitorCheckinVO> page(VisitorCheckinQuery query);

    VisitorCheckinVO detail(Long companyId, Long id);

    Long create(VisitorCheckinRequest request, String idempotencyKey);

    void update(VisitorCheckinUpdateRequest request);

    void enter(Long companyId, Long id, Integer version);

    void reject(Long companyId, Long id, Integer version, String reason);

    void abnormal(Long companyId, Long id, Integer version, String reason);
}
