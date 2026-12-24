package com.bory.gad.expense.budget.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD行政费用预算 Mapper：流水/调整确认时以 lockById 行锁串行化同一预算的余额变更，再配合 CAS 条件更新。 */
@Mapper
public interface ExpenseBudgetMapper extends BaseMapper<ExpenseBudget> {

    /** 事务内锁定预算行（SELECT ... FOR UPDATE），防止并发占用/调整导致余额覆盖。 */
    @Select("SELECT * FROM gad_expense_budget WHERE id = #{id} FOR UPDATE")
    ExpenseBudget lockById(@Param("id") Long id);
}
