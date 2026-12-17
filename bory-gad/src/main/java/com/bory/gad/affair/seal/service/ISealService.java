package com.bory.gad.affair.seal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.seal.dto.SealQuery;
import com.bory.gad.affair.seal.dto.SealUpsertRequest;
import com.bory.gad.affair.seal.vo.SealVO;

/** 印章档案服务（gad_seal）。 */
public interface ISealService {

    IPage<SealVO> page(SealQuery query);

    SealVO detail(Long companyId, Long id);

    String create(SealUpsertRequest request, String rawKey);

    void update(SealUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, String targetStatus, String rawKey);
}
