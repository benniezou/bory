package com.bory.fms.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.dto.VoucherDetail;
import com.bory.fms.domain.dto.VoucherSaveRequest;

/** 会计凭证服务：录入、审核、过账、红字冲销 */
public interface IFmVoucherService
{
    IPage<FmGlVoucher> selectPage(Page<FmGlVoucher> page, FmGlVoucher query,
            LocalDate beginDate, LocalDate endDate);

    VoucherDetail selectDetail(Long id);

    /** 新建或更新草稿凭证，返回凭证ID */
    Long save(VoucherSaveRequest request);

    /** 删除草稿凭证（已审核/已过账不可删） */
    void delete(Long id);

    void review(Long id);

    void unreview(Long id);

    void post(Long id);

    /** 红字冲销已过账凭证，自动过账并返回冲销凭证ID */
    Long reverse(Long id, String reason);
}
