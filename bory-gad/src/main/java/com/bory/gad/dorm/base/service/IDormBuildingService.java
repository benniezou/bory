package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormBuildingQuery;
import com.bory.gad.dorm.base.dto.DormBuildingStatusRequest;
import com.bory.gad.dorm.base.dto.DormBuildingUpsertRequest;
import com.bory.gad.dorm.base.vo.DormBuildingVO;

/** 宿舍楼栋档案服务（编码用户录入，唯一且不可修改）。 */
public interface IDormBuildingService {

    IPage<DormBuildingVO> page(DormBuildingQuery query);

    DormBuildingVO detail( Long id);

    String create(DormBuildingUpsertRequest request, String rawKey);

    void update(DormBuildingUpsertRequest request, String rawKey);

    void changeStatus( Long id, DormBuildingStatusRequest request, String rawKey);
}
