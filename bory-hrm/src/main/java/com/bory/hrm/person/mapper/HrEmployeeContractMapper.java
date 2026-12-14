package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeContract;

import org.apache.ibatis.annotations.Mapper;

/**
 * 劳动合同 Mapper（hr_employee_contract）。
 * <p>
 * 单表读写（分页/按ID/逻辑删除/条件更新）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成，
 * 合同号唯一性由 DB uk_contract_no(company_id, contract_no) 兜底，无自定义 XML 语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeContractMapper extends BaseMapper<HrEmployeeContract>
{
}
