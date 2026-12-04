package com.bory.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.customer.domain.CustomerContact;

/**
 * 客户联系人Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成，无自定义 SQL。
 * 表无 del_flag 列，删除为物理删除。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface CustomerContactMapper extends BaseMapper<CustomerContact>
{
}
