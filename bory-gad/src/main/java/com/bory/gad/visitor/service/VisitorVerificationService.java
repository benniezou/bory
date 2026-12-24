package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorVerificationMatchRequest;
import com.bory.gad.visitor.dto.VisitorVerificationQuery;
import com.bory.gad.visitor.dto.VisitorVerificationRequest;
import com.bory.gad.visitor.vo.VisitorVerificationMatchVO;
import com.bory.gad.visitor.vo.VisitorVerificationResultVO;
import com.bory.gad.visitor.vo.VisitorVerificationVO;

/** 05.5 身份核验。 */
public interface VisitorVerificationService {

    IPage<VisitorVerificationVO> page(VisitorVerificationQuery query);

    VisitorVerificationMatchVO match(VisitorVerificationMatchRequest request);

    VisitorVerificationResultVO verify(VisitorVerificationRequest request, String idempotencyKey);
}
