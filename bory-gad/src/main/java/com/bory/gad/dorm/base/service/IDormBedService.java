package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormBedQuery;
import com.bory.gad.dorm.base.dto.DormBedStatusRequest;
import com.bory.gad.dorm.base.dto.DormBedUpsertRequest;
import com.bory.gad.dorm.base.vo.DormBedVO;

/** 宿舍床位档案服务（OCCUPIED/RESERVED 由入住业务维护；房间内床位序号唯一）。 */
public interface IDormBedService {

    IPage<DormBedVO> page(DormBedQuery query);

    DormBedVO detail(Long companyId, Long id);

    String create(DormBedUpsertRequest request, String rawKey);

    void update(DormBedUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, DormBedStatusRequest request, String rawKey);
}
