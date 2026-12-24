package com.bory.gad.affair.seal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.seal.dto.SealQuery;
import com.bory.gad.affair.seal.dto.SealStatusRequest;
import com.bory.gad.affair.seal.dto.SealUpsertRequest;
import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.gad.affair.seal.vo.SealVO;

import java.util.List;

/** 印章档案服务接口（ADM-09 V2.1）。 */
public interface ISealService {

    IPage<SealVO> page(SealQuery query);

    SealVO detail(Long id);

    String create(SealUpsertRequest request, String rawKey);

    void update(SealUpsertRequest request, String rawKey);

    void changeStatus(Long id, SealStatusRequest request, String rawKey);

    List<SealHistoryVO> history(Long id);
}
