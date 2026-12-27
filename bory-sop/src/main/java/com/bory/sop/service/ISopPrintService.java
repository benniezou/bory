package com.bory.sop.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.sop.domain.SopPrintIssue;
import com.bory.sop.domain.dto.SopPrintIssueRequest;
import com.bory.sop.domain.dto.SopPrintRecoverRequest;

/**
 * 受控打印发放/回收服务（§3.1.14）：份号、水印、回收闭环（含 LOST 挂失）。
 */
public interface ISopPrintService
{
    Long issue(SopPrintIssueRequest request, Long operatorId);

    void recover(Long id, SopPrintRecoverRequest request, Long operatorId);

    IPage<SopPrintIssue> page(SopPrintIssue query, int pageNum, int pageSize);
}
