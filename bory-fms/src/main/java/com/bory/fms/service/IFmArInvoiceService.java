package com.bory.fms.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.dto.ArInvoiceDetail;
import com.bory.fms.domain.dto.ArInvoiceSaveRequest;

/** 应收发票服务：录入、审核、过账（生成并过账 GL 凭证）、红冲 */
public interface IFmArInvoiceService
{
    IPage<FmArInvoice> selectPage(Page<FmArInvoice> page, FmArInvoice query,
            LocalDate beginDate, LocalDate endDate);

    ArInvoiceDetail selectDetail(Long id);

    /** 新建或更新草稿发票，返回发票ID；抬头金额由行汇总派生 */
    Long save(ArInvoiceSaveRequest request);

    /** 删除草稿发票（逻辑删，号码不复用） */
    void delete(Long id);

    void review(Long id);

    /** 过账：生成 GL 凭证并直接审核+过账，回填 voucher_id */
    void post(Long id);

    /** 红冲已过账且零核销的发票，返回冲销凭证ID */
    Long reverse(Long id, String reason);
}
