package com.bory.gad.canteen.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.canteen.finance.domain.CanteenExpenseSyncLog;
import org.apache.ibatis.annotations.Mapper;

/** 餐厅费用归集交接记录 Mapper（gad_canteen_expense_sync_log）。 */
@Mapper
public interface CanteenExpenseSyncLogMapper extends BaseMapper<CanteenExpenseSyncLog> {
}
