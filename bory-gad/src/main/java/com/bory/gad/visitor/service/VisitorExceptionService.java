package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorExceptionQuery;
import com.bory.gad.visitor.dto.VisitorExceptionRequest;
import com.bory.gad.visitor.vo.VisitorExceptionVO;

/** 访客异常事件（05.11）读写服务。 */
public interface VisitorExceptionService {

    IPage<VisitorExceptionVO> page(VisitorExceptionQuery query);

    VisitorExceptionVO detail(Long companyId, Long id);

    /** 异常登记，返回异常事件ID；同幂等键同指纹重放返回原ID。 */
    Long create(VisitorExceptionRequest request, String idempotencyKey);

    /** 受理处理：OPEN → PROCESSING。 */
    void process(Long companyId, Long id, Integer version, Long assignedTo);

    /** 解决：OPEN/PROCESSING → RESOLVED。 */
    void resolve(Long companyId, Long id, Integer version, String resolution);

    /** 复核关闭：RESOLVED → CLOSED。 */
    void verify(Long companyId, Long id, Integer version, String comment);
}
