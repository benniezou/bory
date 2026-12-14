package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployee;

import org.apache.ibatis.annotations.Mapper;

/**
 * 人员身份主档 Mapper。
 * <p>
 * 单表读写（分页/按ID/逻辑删除）全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成，
 * XML 仅登记命名空间，不在 XML 里复制 MP 已覆盖的语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeMapper extends BaseMapper<HrEmployee>
{
}
