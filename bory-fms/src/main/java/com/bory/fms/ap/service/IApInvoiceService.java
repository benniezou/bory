package com.bory.fms.ap.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.dto.ApInvoiceDetail;
import com.bory.fms.ap.domain.dto.ApInvoiceSaveRequest;

/** 应付发票服务：录入、审核、过账（装配凭证并过账）、红冲 */
public interface IApInvoiceService
{
    IPage<ApInvoice> selectPage(Page<ApInvoice> page, ApInvoice query,
            LocalDate beginDate, LocalDate endDate);

    ApInvoiceDetail selectDetail(Long id);

    /** 新建或更新草稿发票，返回发票ID；抬头金额由行汇总派生 */
    Long save(ApInvoiceSaveRequest request);

    /** 删除草稿发票（逻辑删，号码不复用） */
    void delete(Long id);

    void review(Long id);

    /** 过账：按行科目装配 GL 凭证并直接审核+过账，回填 voucher_id */
    void post(Long id);

    /** 红冲已过账且零核销的发票，返回冲销凭证ID */
    Long reverse(Long id, String reason);
}
