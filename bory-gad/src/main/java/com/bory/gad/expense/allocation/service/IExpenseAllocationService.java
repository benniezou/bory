package com.bory.gad.expense.allocation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationActionRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationUpsertRequest;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationValidateVO;

/** GAD-10 批次8B 费用分摊单服务。 */
public interface IExpenseAllocationService {

    IPage<ExpenseAllocationVO> page(ExpenseAllocationQuery query);

    ExpenseAllocationVO detail(Long companyId, Long id);

    String create(ExpenseAllocationUpsertRequest request, String rawKey);

    void update(Long id, ExpenseAllocationUpsertRequest request, String rawKey);

    ExpenseAllocationValidateVO validate(Long companyId, Long id);

    ExpenseAllocationVO recalc(Long companyId, Long id, ExpenseAllocationActionRequest request,
                               String rawKey);

    void confirm(Long companyId, Long id, ExpenseAllocationActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, ExpenseAllocationActionRequest request, String rawKey);
}
