package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorExportQuery;
import com.bory.gad.visitor.dto.VisitorExportRequest;
import com.bory.gad.visitor.vo.VisitorExportTaskVO;

/** 访客档案导出（05.12）：仅白名单字段、手机号掩码、禁止证件号。 */
public interface VisitorExportService {

    IPage<VisitorExportTaskVO> page(VisitorExportQuery query);

    VisitorExportTaskVO detail(Long companyId, Long id);

    /** 创建并同步完成导出任务，返回任务ID（同键同指纹重放返回原任务ID）。 */
    Long create(VisitorExportRequest request, String idempotencyKey);
}
