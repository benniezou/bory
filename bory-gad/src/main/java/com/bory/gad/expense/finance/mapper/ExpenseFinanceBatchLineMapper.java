package com.bory.gad.expense.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatchLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD行政费用财务交接批次明细 Mapper：明细结果回写与批次同步均先锁行再 CAS 更新。 */
@Mapper
public interface ExpenseFinanceBatchLineMapper extends BaseMapper<ExpenseFinanceBatchLine> {

    /** 事务内锁定明细行（SELECT ... FOR UPDATE）。 */
    @Select("SELECT * FROM gad_expense_finance_batch_line WHERE id = #{id} FOR UPDATE")
    ExpenseFinanceBatchLine lockById(@Param("id") Long id);

    /**
     * 统计同一公司内该费用单是否已进入未作废/未整批失败的交接批次（排除 CANCELLED/FAILED），
     * 用于防止同一费用单重复交接给财务。
     */
    @Select("SELECT COUNT(1) FROM gad_expense_finance_batch_line l "
            + "INNER JOIN gad_expense_finance_batch b ON b.id = l.batch_id "
            + "WHERE b.company_id = #{companyId} AND l.expense_id = #{expenseId} "
            + "AND b.batch_status NOT IN ('CANCELLED', 'FAILED')")
    long countByExpenseInActiveBatches(@Param("companyId") Long companyId,
                                       @Param("expenseId") Long expenseId);
}
