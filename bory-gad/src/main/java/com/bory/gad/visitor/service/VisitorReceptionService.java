package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.ReceptionQuery;
import com.bory.gad.visitor.dto.ReceptionRequest;
import com.bory.gad.visitor.vo.ReceptionVO;

/** 访客接待安排（GAD-05 05.8）：查询强制带公司范围，状态流转走独立动作端点。 */
public interface VisitorReceptionService {

    IPage<ReceptionVO> page(ReceptionQuery query);

    ReceptionVO detail(Long companyId, Long id);

    Long create(ReceptionRequest request, String idempotencyKey);

    void update(ReceptionRequest request);

    void start(Long companyId, Long id, Integer version);

    void complete(Long companyId, Long id, Integer version, String result);

    void cancel(Long companyId, Long id, Integer version, String reason);
}
