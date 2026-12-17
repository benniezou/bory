package com.bory.gad.expense.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.base.dto.ExpensePolicyQuery;
import com.bory.gad.expense.base.dto.ExpensePolicyStatusRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyUpsertRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyVersionRequest;
import com.bory.gad.expense.base.vo.ExpensePolicyVO;

/** 行政费用政策服务。 */
public interface IExpensePolicyService {

    IPage<ExpensePolicyVO> page(ExpensePolicyQuery query);

    ExpensePolicyVO detail(Long companyId, Long id);

    String create(ExpensePolicyUpsertRequest request, String rawKey);

    void update(Long id, ExpensePolicyUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ExpensePolicyStatusRequest request, String rawKey);

    String newVersion(Long companyId, Long id, ExpensePolicyVersionRequest request, String rawKey);
}
