package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.FileFolder;
import org.apache.ibatis.annotations.Mapper;

/**
 * 项目文件夹表 Mapper
 *
 * @author bory
 * @date 2026-12-08
 */
@Mapper
public interface FileFolderMapper extends BaseMapper<FileFolder>
{
}
