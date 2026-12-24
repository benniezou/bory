package com.bory.gad.expense.allocation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import org.apache.ibatis.annotations.Mapper;

/** GAD行政费用分摊方案 Mapper。 */
@Mapper
public interface ExpenseAllocationRuleMapper extends BaseMapper<ExpenseAllocationRule> {
}
