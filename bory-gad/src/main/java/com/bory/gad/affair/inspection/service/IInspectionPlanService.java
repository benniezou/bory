package com.bory.gad.affair.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.inspection.dto.InspectionItemsReplaceRequest;
import com.bory.gad.affair.inspection.dto.InspectionPlanQuery;
import com.bory.gad.affair.inspection.dto.InspectionPlanUpsertRequest;
import com.bory.gad.affair.inspection.vo.InspectionItemVO;
import com.bory.gad.affair.inspection.vo.InspectionPlanVO;

import java.util.List;

/** 行政巡检计划与巡检项目服务。 */
public interface IInspectionPlanService {

    IPage<InspectionPlanVO> page(InspectionPlanQuery query);

    InspectionPlanVO detail(Long companyId, Long id);

    String create(InspectionPlanUpsertRequest request, String rawKey);

    void update(Long companyId, Long id, InspectionPlanUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, String targetStatus, String rawKey);

    List<InspectionItemVO> items(Long companyId, Long planId);

    List<InspectionItemVO> replaceItems(Long companyId, Long planId, InspectionItemsReplaceRequest request,
                                        String rawKey);
}
