package com.bory.gad.affair.seal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationFileRequest;
import com.bory.gad.affair.seal.dto.SealApplicationQuery;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.vo.SealApplicationDetailVO;
import com.bory.gad.affair.seal.vo.SealApplicationVO;
import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;

import java.util.List;

/** 用印申请服务接口（ADM-09 V2.1：业务状态管理，无审批工作流）。 */
public interface ISealApplicationService {

    IPage<SealApplicationVO> page(SealApplicationQuery query);

    SealApplicationDetailVO detail(Long id);

    String create(SealApplicationUpsertRequest request, String rawKey);

    void update(SealApplicationUpsertRequest request, String rawKey);

    void register(Long id, SealApplicationActionRequest request, String rawKey);

    void startUse(Long id, SealApplicationActionRequest request, String rawKey);

    void completeUse(Long id, SealApplicationActionRequest request, String rawKey);

    void cancel(Long id, SealApplicationActionRequest request, String rawKey);

    List<SealUsageRecordVO> usages(Long id);

    List<SealHistoryVO> history(Long id);

    String addFile(Long id, SealApplicationFileRequest request, String rawKey);

    void removeFile(Long id, SealApplicationFileRequest request, String rawKey);
}
