package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormTransferActionRequest;
import com.bory.gad.dorm.residence.dto.DormTransferConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormTransferQuery;
import com.bory.gad.dorm.residence.dto.DormTransferUpsertRequest;
import com.bory.gad.dorm.residence.vo.DormTransferVO;

/** GAD-06 批次6B 调宿服务。 */
public interface IDormTransferService {

    IPage<DormTransferVO> page(DormTransferQuery query);

    DormTransferVO detail(Long companyId, Long id);

    String create(DormTransferUpsertRequest request, String rawKey);

    void update(Long id, DormTransferUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, DormTransferConfirmRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormTransferActionRequest request, String rawKey);

    void complete(Long companyId, Long id, DormTransferActionRequest request, String rawKey);
}
