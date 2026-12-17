package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormAllocationActionRequest;
import com.bory.gad.dorm.residence.dto.DormAllocationQuery;
import com.bory.gad.dorm.residence.dto.DormAllocationUpsertRequest;
import com.bory.gad.dorm.residence.vo.DormAllocationVO;

/** GAD-06 批次6B 入住分配服务。 */
public interface IDormAllocationService {

    IPage<DormAllocationVO> page(DormAllocationQuery query);

    DormAllocationVO detail(Long companyId, Long id);

    String create(DormAllocationUpsertRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormAllocationActionRequest request, String rawKey);

    void checkin(Long companyId, Long id, DormAllocationActionRequest request, String rawKey);

    void terminate(Long companyId, Long id, DormAllocationActionRequest request, String rawKey);
}
