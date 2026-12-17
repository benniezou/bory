package com.bory.gad.dorm.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionItemStatusRequest;
import com.bory.gad.dorm.inspection.vo.DormInspectionItemVO;

/** 宿舍检查项目服务（明细表无 company_id，经检查计划校验公司归属）。 */
public interface IDormInspectionItemService {

    IPage<DormInspectionItemVO> page(DormInspectionItemQuery query);

    DormInspectionItemVO detail(Long companyId, Long id);

    String create(DormInspectionItemRequest request, String rawKey);

    void update(Long id, DormInspectionItemRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    void changeStatus(Long companyId, Long id, DormInspectionItemStatusRequest request, String rawKey);
}
