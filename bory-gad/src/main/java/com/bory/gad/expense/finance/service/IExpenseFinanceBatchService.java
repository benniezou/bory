package com.bory.gad.expense.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchResultRequest;
import com.bory.gad.expense.finance.vo.ExpenseFinanceBatchVO;

/** 财务交接批次服务（gad_expense_finance_batch）。 */
public interface IExpenseFinanceBatchService {

    IPage<ExpenseFinanceBatchVO> page(ExpenseFinanceBatchQuery query);

    ExpenseFinanceBatchVO detail(Long companyId, Long id);

    String create(ExpenseFinanceBatchRequest request, String rawKey);

    void update(Long id, ExpenseFinanceBatchRequest request, String rawKey);

    ExpenseFinanceBatchVO validate(Long companyId, Long id, String rawReason, String rawKey);

    ExpenseFinanceBatchVO send(Long companyId, Long id, String rawReason, String rawKey);

    ExpenseFinanceBatchVO markResult(Long companyId, Long id,
                                     ExpenseFinanceBatchResultRequest request, String rawKey);

    ExpenseFinanceBatchVO cancel(Long companyId, Long id, String rawReason, String rawKey);
}
