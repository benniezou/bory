package com.bory.gad.expense.base.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.base.domain.ExpensePolicy;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ExpensePolicyMapper extends BaseMapper<ExpensePolicy> {
}
