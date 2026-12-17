package com.bory.gad.expense.budget.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionCreateRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionQuery;
import com.bory.gad.expense.budget.vo.ExpenseBudgetTransactionVO;

/** GAD-10 批次8B 预算流水服务（按 (company_id, idempotency_key) 幂等登记并原子更新预算余额）。 */
public interface IExpenseBudgetTransactionService {

    IPage<ExpenseBudgetTransactionVO> page(ExpenseBudgetTransactionQuery query);

    ExpenseBudgetTransactionVO detail(Long companyId, Long id);

    String create(ExpenseBudgetTransactionCreateRequest request, String headerKey);
}
