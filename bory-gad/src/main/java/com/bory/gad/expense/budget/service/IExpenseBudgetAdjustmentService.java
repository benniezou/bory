package com.bory.gad.expense.budget.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentUpsertRequest;
import com.bory.gad.expense.budget.vo.ExpenseBudgetAdjustmentVO;

/** GAD-10 批次8B 预算调整单服务（草稿可编辑；确认时同事务原子更新预算 adjusted/available）。 */
public interface IExpenseBudgetAdjustmentService {

    IPage<ExpenseBudgetAdjustmentVO> page(ExpenseBudgetAdjustmentQuery query);

    ExpenseBudgetAdjustmentVO detail(Long companyId, Long id);

    String create(ExpenseBudgetAdjustmentUpsertRequest request, String rawKey);

    void update(Long id, ExpenseBudgetAdjustmentUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, ExpenseBudgetAdjustmentActionRequest request,
                 String rawKey);

    void cancel(Long companyId, Long id, ExpenseBudgetAdjustmentActionRequest request,
                String rawKey);
}
