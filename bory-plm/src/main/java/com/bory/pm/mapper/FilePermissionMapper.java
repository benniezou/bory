package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.FilePermission;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目文件权限表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface FilePermissionMapper extends BaseMapper<FilePermission>
{
}
