package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeExtension;

import org.apache.ibatis.annotations.Mapper;

/**
 * 员工扩展信息 Mapper。
 * <p>
 * 单表读写（按 employee_id 查询/插入/稀疏更新）全部由 MyBatis-Plus BaseMapper +
 * LambdaQueryWrapper 完成，XML 仅登记命名空间。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeExtensionMapper extends BaseMapper<HrEmployeeExtension>
{
}
