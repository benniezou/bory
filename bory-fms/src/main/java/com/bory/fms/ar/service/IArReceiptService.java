package com.bory.fms.ar.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.dto.ArReceiptDetail;
import com.bory.fms.ar.domain.dto.ArReceiptSaveRequest;

/** 应收收款单服务：录入、审核、过账（DR 1002 / CR 1122）、红冲 */
public interface IArReceiptService
{
    IPage<ArReceipt> selectPage(Page<ArReceipt> page, ArReceipt query,
            LocalDate beginDate, LocalDate endDate);

    ArReceiptDetail selectDetail(Long id);

    Long save(ArReceiptSaveRequest request);

    void delete(Long id);

    void review(Long id);

    void post(Long id);

    /** 红冲已过账且零核销的收款单，返回冲销凭证ID */
    Long reverse(Long id, String reason);
}
