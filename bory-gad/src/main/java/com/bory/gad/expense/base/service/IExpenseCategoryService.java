package com.bory.gad.expense.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.base.dto.ExpenseCategoryQuery;
import com.bory.gad.expense.base.dto.ExpenseCategoryStatusRequest;
import com.bory.gad.expense.base.dto.ExpenseCategoryUpsertRequest;
import com.bory.gad.expense.base.vo.ExpenseCategoryVO;

/** 行政费用分类服务。 */
public interface IExpenseCategoryService {

    IPage<ExpenseCategoryVO> page(ExpenseCategoryQuery query);

    ExpenseCategoryVO detail(Long companyId, Long id);

    String create(ExpenseCategoryUpsertRequest request, String rawKey);

    void update(Long id, ExpenseCategoryUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ExpenseCategoryStatusRequest request, String rawKey);
}
