package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorPassExtendRequest;
import com.bory.gad.visitor.dto.VisitorPassIssueRequest;
import com.bory.gad.visitor.dto.VisitorPassQuery;
import com.bory.gad.visitor.vo.VisitorPassCredentialVO;
import com.bory.gad.visitor.vo.VisitorPassVO;

/** 05.7 通行证管理。 */
public interface VisitorPassService {

    IPage<VisitorPassVO> page(VisitorPassQuery query);

    VisitorPassVO detail( Long id);

    VisitorPassCredentialVO credential( Long id);

    Long create(VisitorPassIssueRequest request, String idempotencyKey);

    void returnPass( Long id, Integer version);

    void revoke( Long id, Integer version, String reason);

    void extend(VisitorPassExtendRequest request);

    void markLost( Long id, Integer version, String reason);
}
