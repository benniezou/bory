package com.bory.gad.dorm.base.service;

import com.bory.gad.dorm.base.dto.DormTypeQuery;
import com.bory.gad.dorm.base.dto.DormTypeStatusRequest;
import com.bory.gad.dorm.base.dto.DormTypeUpsertRequest;
import com.bory.gad.dorm.base.vo.DormTypeVO;
import com.baomidou.mybatisplus.core.metadata.IPage;

/** 宿舍类型档案服务（编码用户录入，公司内唯一）。 */
public interface IDormTypeService {

    IPage<DormTypeVO> page(DormTypeQuery query);

    DormTypeVO detail(Long companyId, Long id);

    String create(DormTypeUpsertRequest request, String rawKey);

    void update(DormTypeUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, DormTypeStatusRequest request, String rawKey);
}
