package com.bory.gad.expense.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineResultRequest;
import com.bory.gad.expense.finance.vo.ExpenseFinanceBatchLineVO;

/** 财务交接批次明细服务（gad_expense_finance_batch_line）。 */
public interface IExpenseFinanceBatchLineService {

    IPage<ExpenseFinanceBatchLineVO> page(ExpenseFinanceBatchLineQuery query);

    ExpenseFinanceBatchLineVO detail(Long companyId, Long id);

    String add(ExpenseFinanceBatchLineRequest request, String rawKey);

    void remove(Long companyId, Long id, String rawReason, String rawKey);

    ExpenseFinanceBatchLineVO markResult(Long companyId, Long id,
                                         ExpenseFinanceBatchLineResultRequest request,
                                         String rawKey);
}
