package com.bory.fms.gl.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.dto.VoucherDetail;
import com.bory.fms.gl.domain.dto.VoucherSaveRequest;

/** 会计凭证服务：录入、审核、过账、红字冲销 */
public interface IVoucherService
{
    IPage<GlVoucher> selectPage(Page<GlVoucher> page, GlVoucher query,
            LocalDate beginDate, LocalDate endDate);

    VoucherDetail selectDetail(Long id);

    /** 新建或更新草稿凭证，返回凭证ID。手工录入面：来源键由服务端生成，且不得占用业务域命名空间 */
    Long save(VoucherSaveRequest request);

    /**
     * 内部业务链路建证（如应付发票装配凭证）：允许写入 {@code FinanceConstants.MANAGED_SOURCE_TYPES}
     * 的业务来源键。不得暴露给 REST 面，否则等同把 BORY-12-0338 的来源键预植口子放开。
     */
    Long saveBusinessVoucher(VoucherSaveRequest request);

    /** 删除草稿凭证（已审核/已过账不可删） */
    void delete(Long id);

    void review(Long id);

    void unreview(Long id);

    void post(Long id);

    /** 红字冲销已过账凭证，自动过账并返回冲销凭证ID */
    Long reverse(Long id, String reason);
}
