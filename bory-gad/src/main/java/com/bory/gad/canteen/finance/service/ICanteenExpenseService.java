package com.bory.gad.canteen.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.finance.dto.CanteenExpenseActionRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseUpsertRequest;
import com.bory.gad.canteen.finance.vo.CanteenExpenseVO;

/** 餐厅日常费用服务（gad_canteen_expense）。 */
public interface ICanteenExpenseService {

    IPage<CanteenExpenseVO> page(CanteenExpenseQuery query);

    CanteenExpenseVO detail(Long companyId, Long id);

    String create(CanteenExpenseUpsertRequest request, String rawKey);

    void update(Long id, CanteenExpenseUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, CanteenExpenseActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, CanteenExpenseActionRequest request, String rawKey);
}
