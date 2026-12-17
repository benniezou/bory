package com.bory.gad.dorm.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanStatusRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionPlanUpsertRequest;
import com.bory.gad.dorm.inspection.vo.DormInspectionPlanVO;

/** 宿舍检查计划服务。 */
public interface IDormInspectionPlanService {

    IPage<DormInspectionPlanVO> page(DormInspectionPlanQuery query);

    DormInspectionPlanVO detail(Long companyId, Long id);

    String create(DormInspectionPlanUpsertRequest request, String rawKey);

    void update(Long id, DormInspectionPlanUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, DormInspectionPlanStatusRequest request, String rawKey);
}
