package com.bory.gad.expense.allocation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationLine;
import org.apache.ibatis.annotations.Mapper;

/** GAD行政费用分摊明细 Mapper。 */
@Mapper
public interface ExpenseAllocationLineMapper extends BaseMapper<ExpenseAllocationLine> {
}
