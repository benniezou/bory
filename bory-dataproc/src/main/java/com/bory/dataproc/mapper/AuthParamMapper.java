package com.bory.dataproc.mapper;

import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.domain.AuthParam;

/**
 * 接口参数Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，自动获得单表 CRUD 操作。
 * 额外定义了批量查询和批量插入方法，用于接口定义列表查询时批量填充参数，
 * 以及新增/更新接口定义时批量保存参数。
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
public interface AuthParamMapper extends BaseMapper<AuthParam>
{
    /**
     * 根据ID物理删除接口参数（绕过@TableLogic）
     *
     * @param id 接口参数ID
     * @return 受影响的行数
     */
    int physicalDeleteById(@org.apache.ibatis.annotations.Param("id") Long id);

    /**
     * 根据接口定义ID物理删除所有关联参数（绕过@TableLogic，用于先删后插场景）
     *
     * @param definitionId 接口定义ID
     * @return 受影响的行数
     */
    int deleteByDefinitionId(@org.apache.ibatis.annotations.Param("definitionId") Long definitionId);

    /**
     * 根据接口定义ID列表批量查询参数
     *
     * @param apiIds 接口定义ID集合
     * @return 参数列表
     */
    List<AuthParam> selectParamsByApiIds(@org.apache.ibatis.annotations.Param("apiIds") List<Long> apiIds);

    /**
     * 批量插入接口参数
     *
     * @param list 参数列表
     * @return 受影响的行数
     */
    int insertBatch(@org.apache.ibatis.annotations.Param("list") List<AuthParam> list);
}
