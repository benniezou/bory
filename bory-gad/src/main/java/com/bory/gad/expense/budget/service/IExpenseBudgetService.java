package com.bory.gad.expense.budget.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.budget.dto.ExpenseBudgetActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetStatusRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetUpsertRequest;
import com.bory.gad.expense.budget.vo.ExpenseBudgetVO;

/** GAD-10 批次8B 行政费用预算服务。 */
public interface IExpenseBudgetService {

    IPage<ExpenseBudgetVO> page(ExpenseBudgetQuery query);

    ExpenseBudgetVO detail(Long companyId, Long id);

    String create(ExpenseBudgetUpsertRequest request, String rawKey);

    void update(Long id, ExpenseBudgetUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ExpenseBudgetStatusRequest request, String rawKey);

    ExpenseBudgetVO recalc(Long companyId, Long id, ExpenseBudgetActionRequest request,
                           String rawKey);
}
