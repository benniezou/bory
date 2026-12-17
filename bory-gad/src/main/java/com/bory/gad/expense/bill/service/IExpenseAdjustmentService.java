package com.bory.gad.expense.bill.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentQuery;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentUpsertRequest;
import com.bory.gad.expense.bill.vo.ExpenseAdjustmentVO;

/** 行政费用调整冲销服务。 */
public interface IExpenseAdjustmentService {

    IPage<ExpenseAdjustmentVO> page(ExpenseAdjustmentQuery query);

    ExpenseAdjustmentVO detail(Long companyId, Long id);

    String create(ExpenseAdjustmentUpsertRequest request, String rawKey);

    void update(Long id, ExpenseAdjustmentUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, ExpenseAdjustmentActionRequest request, String rawKey);

    void post(Long companyId, Long id, ExpenseAdjustmentActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, ExpenseAdjustmentActionRequest request, String rawKey);
}
