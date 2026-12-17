package com.bory.gad.canteen.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncCollectRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncFailRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncLogQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncReverseRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncSuccessRequest;
import com.bory.gad.canteen.finance.vo.CanteenExpenseSyncCheckVO;
import com.bory.gad.canteen.finance.vo.CanteenExpenseSyncLogVO;

/** 餐厅费用归集交接服务（gad_canteen_expense_sync_log，GAD-10 幂等交接协议）。 */
public interface ICanteenExpenseSyncService {

    IPage<CanteenExpenseSyncLogVO> page(CanteenExpenseSyncLogQuery query);

    CanteenExpenseSyncLogVO detail(Long companyId, Long id);

    CanteenExpenseSyncCheckVO check(Long companyId, Long expenseId);

    String collect(CanteenExpenseSyncCollectRequest request, String rawKey);

    void markSuccess(Long companyId, Long id, CanteenExpenseSyncSuccessRequest request, String rawKey);

    void markFailed(Long companyId, Long id, CanteenExpenseSyncFailRequest request, String rawKey);

    void reverse(Long companyId, Long id, CanteenExpenseSyncReverseRequest request, String rawKey);
}
