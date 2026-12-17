package com.bory.gad.expense.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.expense.finance.domain.ExpenseFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD行政费用附件关联 Mapper。 */
@Mapper
public interface ExpenseFileMapper extends BaseMapper<ExpenseFile> {

    /** 事务内锁定附件关联行（SELECT ... FOR UPDATE），配合 CAS 切换绑定/解绑状态。 */
    @Select("SELECT * FROM gad_expense_file WHERE id = #{id} FOR UPDATE")
    ExpenseFile lockById(@Param("id") Long id);
}
