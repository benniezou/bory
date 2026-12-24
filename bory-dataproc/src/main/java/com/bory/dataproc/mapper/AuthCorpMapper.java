package com.bory.dataproc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.domain.AuthCorp;
import org.apache.ibatis.annotations.Param;

/**
 * 公司信息Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，自动获得单表 CRUD 操作。
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
public interface AuthCorpMapper extends BaseMapper<AuthCorp>
{
    /**
     * 根据应用ID查询来源公司信息
     *
     * @param appId 应用主键ID
     * @return 公司信息
     */
    AuthCorp selectCorpByAppId(@Param("appId") Long appId);
}
