package com.bory.gad.expense.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.finance.dto.ExpenseExceptionQuery;
import com.bory.gad.expense.finance.dto.ExpenseExceptionRequest;
import com.bory.gad.expense.finance.dto.ExpenseExceptionResolveRequest;
import com.bory.gad.expense.finance.vo.ExpenseExceptionVO;

/** 行政费用异常记录服务（gad_expense_exception）。 */
public interface IExpenseExceptionService {

    IPage<ExpenseExceptionVO> page(ExpenseExceptionQuery query);

    ExpenseExceptionVO detail(Long companyId, Long id);

    String create(ExpenseExceptionRequest request, String rawKey);

    ExpenseExceptionVO handle(Long companyId, Long id, Long assignedEmployeeId,
                              String rawReason, String rawKey);

    ExpenseExceptionVO resolve(Long companyId, Long id, ExpenseExceptionResolveRequest request,
                               String rawKey);

    ExpenseExceptionVO close(Long companyId, Long id, String rawReason, String rawKey);
}
