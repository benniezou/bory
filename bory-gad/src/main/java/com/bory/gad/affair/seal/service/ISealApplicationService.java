package com.bory.gad.affair.seal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationQuery;
import com.bory.gad.affair.seal.dto.SealApplicationReviewRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUseRequest;
import com.bory.gad.affair.seal.vo.SealApplicationDetailVO;
import com.bory.gad.affair.seal.vo.SealApplicationVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;

import java.util.List;

/** 用印申请与实际用印服务（gad_seal_application / gad_seal_usage_record）。 */
public interface ISealApplicationService {

    IPage<SealApplicationVO> page(SealApplicationQuery query);

    SealApplicationDetailVO detail(Long companyId, Long id);

    List<SealUsageRecordVO> usages(Long companyId, Long id);

    String create(SealApplicationUpsertRequest request, String rawKey);

    void update(SealApplicationUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void review(Long companyId, Long id, SealApplicationReviewRequest request, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, SealApplicationActionRequest request, String rawKey);

    String use(Long companyId, Long id, SealApplicationUseRequest request, String rawKey);
}
