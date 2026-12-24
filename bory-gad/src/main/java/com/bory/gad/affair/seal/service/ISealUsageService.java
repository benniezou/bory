package com.bory.gad.affair.seal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.seal.dto.SealUsageQuery;
import com.bory.gad.affair.seal.dto.SealUsageRequest;
import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;

import java.util.List;

/** 实际用印记录服务接口（独立于申请状态维护）。 */
public interface ISealUsageService {

    IPage<SealUsageRecordVO> page(SealUsageQuery query);

    SealUsageRecordVO detail(Long id);

    String create(SealUsageRequest request, String rawKey);

    void update(Long id, SealUsageRequest request, String rawKey);

    void start(Long id, SealUsageRequest request, String rawKey);

    void complete(Long id, SealUsageRequest request, String rawKey);

    void cancel(Long id, SealUsageRequest request, String rawKey);

    List<SealHistoryVO> history(Long id);
}
