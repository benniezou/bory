package com.bory.fms.gl.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.gl.domain.GlLedger;

/** 明细账服务 */
public interface ILedgerService
{
    /**
     * 明细分页：subjectId 为任一上级科目时自动展开其全部末级后代。
     */
    IPage<GlLedger> selectPage(Page<GlLedger> page, Long periodId, Long subjectId,
            String currencyCode, String voucherNo, LocalDate beginDate, LocalDate endDate);
}
