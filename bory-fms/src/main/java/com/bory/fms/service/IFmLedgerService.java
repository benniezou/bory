package com.bory.fms.service;

import java.time.LocalDate;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmGlLedger;

/** 明细账服务 */
public interface IFmLedgerService
{
    /**
     * 明细分页：subjectId 为任一上级科目时自动展开其全部末级后代。
     */
    IPage<FmGlLedger> selectPage(Page<FmGlLedger> page, Long periodId, Long subjectId,
            String currencyCode, String voucherNo, LocalDate beginDate, LocalDate endDate);
}
