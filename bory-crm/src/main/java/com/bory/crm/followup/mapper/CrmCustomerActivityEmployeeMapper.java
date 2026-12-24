package com.bory.crm.followup.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.followup.domain.CrmCustomerActivityEmployee;

public interface CrmCustomerActivityEmployeeMapper extends BaseMapper<CrmCustomerActivityEmployee>
{
    /**
     * 关联表唯一键不含 del_flag，重建参与人前物理清理，避免与逻辑删除行冲突。
     */
    @Delete("DELETE FROM crm_customer_activity_employee WHERE activity_id = #{activityId} AND company_id = #{companyId}")
    int deleteByActivity(@Param("activityId") Long activityId, @Param("companyId") Long companyId);
}
