package com.bory.gad.canteen.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import org.apache.ibatis.annotations.Mapper;

/** 餐厅日常费用 Mapper（gad_canteen_expense）。 */
@Mapper
public interface CanteenExpenseMapper extends BaseMapper<CanteenExpense> {
}
