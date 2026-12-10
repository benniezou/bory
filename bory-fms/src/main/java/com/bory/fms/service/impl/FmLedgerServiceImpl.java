package com.bory.fms.service.impl;

import java.time.LocalDate;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmGlLedger;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.service.IFmLedgerService;
import com.bory.fms.service.IFmSubjectService;
import com.bory.fms.support.SubjectTreeUtils;
import org.springframework.stereotype.Service;

@Service
public class FmLedgerServiceImpl implements IFmLedgerService
{
    private final FmGlLedgerMapper ledgerMapper;
    private final IFmSubjectService subjectService;

    public FmLedgerServiceImpl(FmGlLedgerMapper ledgerMapper, IFmSubjectService subjectService)
    {
        this.ledgerMapper = ledgerMapper;
        this.subjectService = subjectService;
    }

    @Override
    public IPage<FmGlLedger> selectPage(Page<FmGlLedger> page, Long periodId, Long subjectId,
            String currencyCode, String voucherNo, LocalDate beginDate, LocalDate endDate)
    {
        List<Long> subjectIds = SubjectTreeUtils.selfAndDescendantIds(
                subjectService.selectAll(false), subjectId);
        return ledgerMapper.selectLedgerPage(page, periodId, subjectIds, currencyCode,
                voucherNo, beginDate, endDate);
    }
}
