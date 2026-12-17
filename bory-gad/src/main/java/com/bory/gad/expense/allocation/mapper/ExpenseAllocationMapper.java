package com.bory.gad.expense.allocation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import org.apache.ibatis.annotations.Mapper;

/** GAD行政费用分摊单 Mapper（写操作均以状态条件 CAS 更新）。 */
@Mapper
public interface ExpenseAllocationMapper extends BaseMapper<ExpenseAllocation> {
}
