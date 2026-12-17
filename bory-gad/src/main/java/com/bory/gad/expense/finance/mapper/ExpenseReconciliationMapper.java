package com.bory.gad.expense.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.finance.domain.ExpenseReconciliation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD行政费用财务对账记录 Mapper。 */
@Mapper
public interface ExpenseReconciliationMapper extends BaseMapper<ExpenseReconciliation> {

    /** 事务内锁定对账行（SELECT ... FOR UPDATE），配合 CAS 推动确认/关闭。 */
    @Select("SELECT * FROM gad_expense_reconciliation WHERE id = #{id} FOR UPDATE")
    ExpenseReconciliation lockById(@Param("id") Long id);
}
