package com.bory.fms.ap.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.ap.domain.ApPayment;
import com.bory.fms.ap.domain.dto.ApPaymentDetail;
import com.bory.fms.ap.domain.dto.ApPaymentSaveRequest;

/** 应付付款单服务：录入、审核、过账（模板 AP_PAYMENT：DR 2202 / CR 1002+OO01）、红冲 */
public interface IApPaymentService
{
    IPage<ApPayment> selectPage(Page<ApPayment> page, ApPayment query,
            LocalDate beginDate, LocalDate endDate);

    ApPaymentDetail selectDetail(Long id);

    Long save(ApPaymentSaveRequest request);

    void delete(Long id);

    void review(Long id);

    void post(Long id);

    /** 红冲已过账且零核销的付款单，返回冲销凭证ID */
    Long reverse(Long id, String reason);
}
