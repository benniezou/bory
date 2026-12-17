package com.bory.gad.expense.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationQuery;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationRequest;
import com.bory.gad.expense.finance.vo.ExpenseReconciliationVO;

/** 财务对账记录服务（gad_expense_reconciliation）。 */
public interface IExpenseReconciliationService {

    IPage<ExpenseReconciliationVO> page(ExpenseReconciliationQuery query);

    ExpenseReconciliationVO detail(Long companyId, Long id);

    String create(ExpenseReconciliationRequest request, String rawKey);

    ExpenseReconciliationVO confirm(Long companyId, Long id, String rawDifferenceReason,
                                    String rawReason, String rawKey);

    ExpenseReconciliationVO close(Long companyId, Long id, String rawDifferenceReason,
                                  String rawReason, String rawKey);
}
