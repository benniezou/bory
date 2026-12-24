package com.bory.gad.expense.budget.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.budget.domain.ExpenseBudgetTransaction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD行政费用预算流水 Mapper：(idempotency_key) 唯一，按此键回读已有流水实现幂等重放。 */
@Mapper
public interface ExpenseBudgetTransactionMapper extends BaseMapper<ExpenseBudgetTransaction> {

    /** 按幂等键查询已登记流水（幂等重放判定）。 */
    @Select("SELECT * FROM gad_expense_budget_transaction "
            + "WHERE idempotency_key = #{idempotencyKey} LIMIT 1")
    ExpenseBudgetTransaction selectByIdempotencyKey(
            
            @Param("idempotencyKey") String idempotencyKey);
}
