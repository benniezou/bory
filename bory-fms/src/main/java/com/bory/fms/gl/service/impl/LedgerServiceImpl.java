package com.bory.fms.gl.service.impl;

import java.time.LocalDate;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.gl.domain.GlLedger;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.service.ILedgerService;
import com.bory.fms.gl.service.ISubjectService;
import com.bory.fms.gl.support.SubjectTreeUtils;
import org.springframework.stereotype.Service;

@Service
public class LedgerServiceImpl implements ILedgerService
{
    private final GlLedgerMapper ledgerMapper;
    private final ISubjectService subjectService;

    public LedgerServiceImpl(GlLedgerMapper ledgerMapper, ISubjectService subjectService)
    {
        this.ledgerMapper = ledgerMapper;
        this.subjectService = subjectService;
    }

    @Override
    public IPage<GlLedger> selectPage(Page<GlLedger> page, Long periodId, Long subjectId,
            String currencyCode, String voucherNo, LocalDate beginDate, LocalDate endDate)
    {
        List<Long> subjectIds = SubjectTreeUtils.selfAndDescendantIds(
                subjectService.selectAll(false), subjectId);
        return ledgerMapper.selectLedgerPage(page, periodId, subjectIds, currencyCode,
                voucherNo, beginDate, endDate);
    }
}
