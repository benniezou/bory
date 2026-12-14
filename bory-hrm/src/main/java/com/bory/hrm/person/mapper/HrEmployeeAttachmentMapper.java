package com.bory.hrm.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.person.domain.HrEmployeeAttachment;

import org.apache.ibatis.annotations.Mapper;

/**
 * 员工附件元数据 Mapper（hr_employee_attachment）。
 * <p>
 * 单表读写全部由 MyBatis-Plus BaseMapper + LambdaQueryWrapper 完成；
 * 该表无 del_flag，deleteById 即物理删除（remove 口径），无自定义 XML 语句。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrEmployeeAttachmentMapper extends BaseMapper<HrEmployeeAttachment>
{
}
