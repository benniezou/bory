package com.bory.gad.expense.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.finance.dto.ExpenseFileBindRequest;
import com.bory.gad.expense.finance.dto.ExpenseFileQuery;
import com.bory.gad.expense.finance.vo.ExpenseFileVO;

/** 行政费用附件关联服务（gad_expense_file）。 */
public interface IExpenseFileService {

    IPage<ExpenseFileVO> page(ExpenseFileQuery query);

    ExpenseFileVO detail(Long companyId, Long id);

    String bind(ExpenseFileBindRequest request, String rawKey);

    ExpenseFileVO unbind(Long companyId, Long id, String rawReason, String rawKey);
}
