package com.bory.gad.report.run.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.run.dto.ReportQueryProfileActionRequest;
import com.bory.gad.report.run.dto.ReportQueryProfileQuery;
import com.bory.gad.report.run.dto.ReportQueryProfileUpsertRequest;
import com.bory.gad.report.run.vo.ReportQueryProfileVO;

/** 用户报表查询方案服务。 */
public interface IReportQueryProfileService {

    IPage<ReportQueryProfileVO> page(ReportQueryProfileQuery query);

    ReportQueryProfileVO detail( Long id);

    String create(ReportQueryProfileUpsertRequest request, String rawKey);

    void update(Long id, ReportQueryProfileUpsertRequest request, String rawKey);

    void setDefault( Long id, ReportQueryProfileActionRequest request,
                    String rawKey);

    void changeStatus( Long id, ReportQueryProfileActionRequest request,
                      String rawKey);
}
