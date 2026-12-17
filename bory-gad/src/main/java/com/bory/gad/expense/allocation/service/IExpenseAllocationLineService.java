package com.bory.gad.expense.allocation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineReplaceRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineRequest;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationLineVO;

/** GAD-10 批次8B 费用分摊明细服务（仅所属分摊单 DRAFT 时可增/改/删/整体替换）。 */
public interface IExpenseAllocationLineService {

    IPage<ExpenseAllocationLineVO> page(ExpenseAllocationLineQuery query);

    ExpenseAllocationLineVO detail(Long companyId, Long id);

    String add(ExpenseAllocationLineRequest request, String rawKey);

    void update(Long id, ExpenseAllocationLineRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    int replace(ExpenseAllocationLineReplaceRequest request, String rawKey);
}
