package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormFloorQuery;
import com.bory.gad.dorm.base.dto.DormFloorStatusRequest;
import com.bory.gad.dorm.base.dto.DormFloorUpsertRequest;
import com.bory.gad.dorm.base.vo.DormFloorVO;

/** 宿舍楼层档案服务（楼层表无归属列，按所属楼栋校验；楼栋内编码与序号唯一）。 */
public interface IDormFloorService {

    IPage<DormFloorVO> page(DormFloorQuery query);

    DormFloorVO detail( Long id);

    String create(DormFloorUpsertRequest request, String rawKey);

    void update(DormFloorUpsertRequest request, String rawKey);

    void changeStatus( Long id, DormFloorStatusRequest request, String rawKey);
}
