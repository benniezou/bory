package com.bory.gad.expense.bill.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.bill.dto.ExpenseBillActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillSourceQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillUpsertRequest;
import com.bory.gad.expense.bill.vo.ExpenseBillSourceCheckVO;
import com.bory.gad.expense.bill.vo.ExpenseBillVO;

/** 行政费用单服务：直接/来源归集创建、详情查询、审核流转、过账关闭与来源幂等能力。 */
public interface IExpenseBillService {

    IPage<ExpenseBillVO> page(ExpenseBillQuery query);

    ExpenseBillVO detail(Long companyId, Long id);

    String create(ExpenseBillUpsertRequest request, String rawKey);

    String createFromSource(ExpenseBillUpsertRequest request, String rawKey);

    ExpenseBillSourceCheckVO checkSource(ExpenseBillSourceQuery query);

    Long findExpenseIdBySource(Long companyId, String sourceDomain, String sourceBusinessType,
                               Long sourceBusinessId, Long sourceLineId);

    Long findExpenseIdBySourceEvent(Long companyId, String sourceEventId);

    void update(Long id, ExpenseBillUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey);

    void approve(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey);

    void reject(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey);

    void returnForRevision(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey);

    void post(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey);

    void close(Long companyId, Long id, ExpenseBillActionRequest request, String rawKey);
}
