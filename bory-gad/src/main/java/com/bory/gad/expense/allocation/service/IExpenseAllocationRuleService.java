package com.bory.gad.expense.allocation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRulePreviewRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleStatusRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleUpsertRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleVersionRequest;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationRulePreviewVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationRuleVO;

/** GAD-10 批次8B 费用分摊规则服务。 */
public interface IExpenseAllocationRuleService {

    IPage<ExpenseAllocationRuleVO> page(ExpenseAllocationRuleQuery query);

    ExpenseAllocationRuleVO detail(Long companyId, Long id);

    String create(ExpenseAllocationRuleUpsertRequest request, String rawKey);

    void update(Long id, ExpenseAllocationRuleUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ExpenseAllocationRuleStatusRequest request,
                      String rawKey);

    String createVersion(Long companyId, Long id, ExpenseAllocationRuleVersionRequest request,
                         String rawKey);

    ExpenseAllocationRulePreviewVO preview(Long companyId, Long id,
                                           ExpenseAllocationRulePreviewRequest request);
}
