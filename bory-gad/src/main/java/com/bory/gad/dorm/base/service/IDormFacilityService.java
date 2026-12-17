package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormFacilityQuery;
import com.bory.gad.dorm.base.dto.DormFacilityStatusRequest;
import com.bory.gad.dorm.base.dto.DormFacilityUpsertRequest;
import com.bory.gad.dorm.base.vo.DormFacilityVO;

/** 宿舍设施档案服务（编码用户录入，公司内唯一）。 */
public interface IDormFacilityService {

    IPage<DormFacilityVO> page(DormFacilityQuery query);

    DormFacilityVO detail(Long companyId, Long id);

    String create(DormFacilityUpsertRequest request, String rawKey);

    void update(DormFacilityUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, DormFacilityStatusRequest request, String rawKey);
}
