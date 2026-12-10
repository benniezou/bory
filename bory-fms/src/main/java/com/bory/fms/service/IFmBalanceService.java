package com.bory.fms.service;

import java.util.List;
import com.bory.fms.domain.FmGlBalance;

/** 科目余额服务 */
public interface IFmBalanceService
{
    /** 期间余额视图；subjectId 可传上级科目（自动展开后代），onlyNonZero 过滤全零行 */
    List<FmGlBalance> selectView(Long periodId, Long subjectId, String currencyCode, boolean onlyNonZero);

    /** 按明细账重算某期间余额（已封账期间需先反结账；后续期间已有过账数据时禁止重算） */
    void recalc(Long periodId);
}
