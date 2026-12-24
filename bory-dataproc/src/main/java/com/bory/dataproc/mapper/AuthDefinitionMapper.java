package com.bory.dataproc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.domain.AuthDefinition;
import org.apache.ibatis.annotations.Param;

/**
 * 接口定义Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，自动获得单表 CRUD 操作。
 * 额外定义了物理删除方法，用于绕过 @TableLogic 逻辑删除机制，
 * 在新增接口前清除唯一键冲突的已逻辑删除记录。
 * </p>
 *
 * @author bory
 * @date 2026-09-18
 */
public interface AuthDefinitionMapper extends BaseMapper<AuthDefinition>
{
    /**
     * 根据应用ID和接口名称物理删除记录（绕过@TableLogic）
     * <p>
     * 用途：在新增接口定义前，清除已逻辑删除的同名记录，避免唯一键约束冲突。
     * </p>
     *
     * @param appId   应用ID
     * @param apiName 接口名称
     * @return 受影响的行数
     */
    int physicalDeleteByAppIdAndApiName(@Param("appId") Long appId, @Param("apiName") String apiName);
}