package com.bory.gad.dorm.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultReplaceRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultRequest;
import com.bory.gad.dorm.inspection.vo.DormInspectionResultVO;

/** 宿舍检查结果明细服务（明细表无 company_id，经检查记录校验公司归属）。 */
public interface IDormInspectionResultService {

    IPage<DormInspectionResultVO> page(DormInspectionResultQuery query);

    DormInspectionResultVO detail(Long companyId, Long id);

    String add(DormInspectionResultRequest request, String rawKey);

    void update(Long id, DormInspectionResultRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    int replace(DormInspectionResultReplaceRequest request, String rawKey);
}
