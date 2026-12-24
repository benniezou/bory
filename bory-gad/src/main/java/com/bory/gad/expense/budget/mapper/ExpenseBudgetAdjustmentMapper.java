package com.bory.gad.expense.budget.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.budget.domain.ExpenseBudgetAdjustment;
import org.apache.ibatis.annotations.Mapper;

/** GAD行政费用预算调整 Mapper（写操作均以状态条件 CAS 更新）。 */
@Mapper
public interface ExpenseBudgetAdjustmentMapper extends BaseMapper<ExpenseBudgetAdjustment> {
}
