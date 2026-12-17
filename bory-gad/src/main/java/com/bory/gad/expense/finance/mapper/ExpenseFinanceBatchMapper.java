package com.bory.gad.expense.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD行政费用财务交接批次 Mapper：状态流转以 lockById 行锁串行化，再配合 CAS 条件更新。 */
@Mapper
public interface ExpenseFinanceBatchMapper extends BaseMapper<ExpenseFinanceBatch> {

    /** 事务内锁定批次行（SELECT ... FOR UPDATE），防止并发校验/发送/回写/取消相互覆盖。 */
    @Select("SELECT * FROM gad_expense_finance_batch WHERE id = #{id} FOR UPDATE")
    ExpenseFinanceBatch lockById(@Param("id") Long id);
}
