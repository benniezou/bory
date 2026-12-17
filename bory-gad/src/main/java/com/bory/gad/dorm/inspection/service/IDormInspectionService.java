package com.bory.gad.dorm.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.inspection.dto.DormInspectionActionRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionUpsertRequest;
import com.bory.gad.dorm.inspection.vo.DormInspectionVO;

/** 宿舍检查执行记录服务。 */
public interface IDormInspectionService {

    IPage<DormInspectionVO> page(DormInspectionQuery query);

    DormInspectionVO detail(Long companyId, Long id);

    String create(DormInspectionUpsertRequest request, String rawKey);

    void update(Long id, DormInspectionUpsertRequest request, String rawKey);

    void complete(Long companyId, Long id, DormInspectionActionRequest request, String rawKey);

    void verify(Long companyId, Long id, DormInspectionActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormInspectionActionRequest request, String rawKey);
}
