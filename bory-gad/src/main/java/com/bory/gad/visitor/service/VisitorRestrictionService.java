package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorRestrictionExtendRequest;
import com.bory.gad.visitor.dto.VisitorRestrictionQuery;
import com.bory.gad.visitor.dto.VisitorRestrictionRequest;
import com.bory.gad.visitor.vo.VisitorRestrictionVO;

/** 访客限制名单（05.11）读写服务。 */
public interface VisitorRestrictionService {

    IPage<VisitorRestrictionVO> page(VisitorRestrictionQuery query);

    VisitorRestrictionVO detail(Long companyId, Long id);

    /** 限制名单新增（状态 PENDING），返回限制记录ID；同幂等键同指纹重放返回原ID。 */
    Long create(VisitorRestrictionRequest request, String idempotencyKey);

    /** 复核确认：PENDING → ACTIVE（提出人不得自审）。 */
    void confirm(Long companyId, Long id, Integer version, String note);

    /** 复核驳回：PENDING → REVOKED。 */
    void reject(Long companyId, Long id, Integer version, String reason);

    /** 解除：PENDING/ACTIVE → REVOKED。 */
    void revoke(Long companyId, Long id, Integer version, String reason);

    /** 期限变更：ACTIVE 记录延长失效时间，并留复核历史。 */
    void extend(Long id, VisitorRestrictionExtendRequest request);
}
