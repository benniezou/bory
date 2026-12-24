package com.bory.gad.expense.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.finance.domain.ExpenseException;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD行政费用异常记录 Mapper。 */
@Mapper
public interface ExpenseExceptionMapper extends BaseMapper<ExpenseException> {

    /** 事务内锁定异常记录行（SELECT ... FOR UPDATE），配合 CAS 推动处理/解决/关闭。 */
    @Select("SELECT * FROM gad_expense_exception WHERE id = #{id} FOR UPDATE")
    ExpenseException lockById(@Param("id") Long id);
}
