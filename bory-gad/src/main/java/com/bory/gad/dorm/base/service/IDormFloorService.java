package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormFloorQuery;
import com.bory.gad.dorm.base.dto.DormFloorStatusRequest;
import com.bory.gad.dorm.base.dto.DormFloorUpsertRequest;
import com.bory.gad.dorm.base.vo.DormFloorVO;

/** 宿舍楼层档案服务（楼层表无 company_id，按所属楼栋做公司隔离；楼栋内编码与序号唯一）。 */
public interface IDormFloorService {

    IPage<DormFloorVO> page(DormFloorQuery query);

    DormFloorVO detail(Long companyId, Long id);

    String create(DormFloorUpsertRequest request, String rawKey);

    void update(DormFloorUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, DormFloorStatusRequest request, String rawKey);
}
