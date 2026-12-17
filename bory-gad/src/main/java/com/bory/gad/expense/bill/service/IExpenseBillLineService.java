package com.bory.gad.expense.bill.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.expense.bill.dto.ExpenseBillLineQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillLineReplaceRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillLineRequest;
import com.bory.gad.expense.bill.vo.ExpenseBillLineVO;

/** 行政费用明细服务：仅 DRAFT 费用单可增改删与整体替换，并联动主单金额。 */
public interface IExpenseBillLineService {

    IPage<ExpenseBillLineVO> page(ExpenseBillLineQuery query);

    ExpenseBillLineVO detail(Long companyId, Long id);

    String add(ExpenseBillLineRequest request, String rawKey);

    void update(Long id, ExpenseBillLineRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    String replace(ExpenseBillLineReplaceRequest request, String rawKey);
}
