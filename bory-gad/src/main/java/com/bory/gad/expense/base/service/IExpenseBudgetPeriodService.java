package com.bory.gad.expense.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodQuery;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodStatusRequest;
import com.bory.gad.expense.base.dto.ExpenseBudgetPeriodUpsertRequest;
import com.bory.gad.expense.base.vo.ExpenseBudgetPeriodVO;

/** 行政费用预算期间服务。 */
public interface IExpenseBudgetPeriodService {

    IPage<ExpenseBudgetPeriodVO> page(ExpenseBudgetPeriodQuery query);

    ExpenseBudgetPeriodVO detail(Long companyId, Long id);

    String create(ExpenseBudgetPeriodUpsertRequest request, String rawKey);

    void update(Long id, ExpenseBudgetPeriodUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ExpenseBudgetPeriodStatusRequest request, String rawKey);
}
