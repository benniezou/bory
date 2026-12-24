package com.bory.gad.affair.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCancelRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCompleteRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationProcessRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationQuery;
import com.bory.gad.affair.inspection.dto.InspectionRectificationRecheckRequest;
import com.bory.gad.affair.inspection.vo.InspectionRectificationVO;

/** 行政巡检整改记录服务。 */
public interface IInspectionRectificationService {

    IPage<InspectionRectificationVO> page(InspectionRectificationQuery query);

    InspectionRectificationVO detail( Long id);

    void process( Long id, InspectionRectificationProcessRequest request, String rawKey);

    void complete( Long id, InspectionRectificationCompleteRequest request, String rawKey);

    void recheck( Long id, InspectionRectificationRecheckRequest request, String rawKey);

    void cancel( Long id, InspectionRectificationCancelRequest request, String rawKey);
}
