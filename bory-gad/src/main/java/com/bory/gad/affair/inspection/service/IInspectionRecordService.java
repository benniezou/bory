package com.bory.gad.affair.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.inspection.dto.InspectionRecordActionRequest;
import com.bory.gad.affair.inspection.dto.InspectionRecordQuery;
import com.bory.gad.affair.inspection.dto.InspectionRecordUpsertRequest;
import com.bory.gad.affair.inspection.vo.InspectionRecordDetailVO;
import com.bory.gad.affair.inspection.vo.InspectionRecordVO;

/** 行政巡检记录与结果明细服务。 */
public interface IInspectionRecordService {

    IPage<InspectionRecordVO> page(InspectionRecordQuery query);

    InspectionRecordDetailVO detail(Long companyId, Long id);

    String create(InspectionRecordUpsertRequest request, String rawKey);

    void update(Long companyId, Long id, InspectionRecordUpsertRequest request, String rawKey);

    void complete(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, InspectionRecordActionRequest request, String rawKey);
}
