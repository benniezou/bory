package com.bory.dataproc.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dataproc.domain.AuthDefinition;

/**
 * 接口定义Service接口
 * <p>
 * 定义接口定义的业务操作方法，包括 CRUD 和选择器查询。
 * 新增/更新时会同步管理关联的接口参数（先删后插策略）。
 * 删除时会级联删除关联的接口参数。
 * </p>
 *
 * @author bory
 * @date 2026-09-18
 */
public interface IAuthDefinitionService
{
    /**
     * 根据ID查询接口定义（含关联的参数列表和应用信息）
     *
     * @param id 接口定义主键ID
     * @return 接口定义信息
     */
    AuthDefinition selectDefinitionById(Long id);
    /**
     * 根据ID查询接口定义s（含关联的参数列表和应用信息）
     *
     * @param ids 接口定义主键ID
     * @return 接口定义信息
     */
    List<AuthDefinition> selectDefinitionByIds(List<Long> ids);

    /**
     * 查询接口定义列表（含关联的参数列表和应用信息）
     *
     * @param definition 查询条件（支持按接口名称、接口路径模糊查询）
     * @return 接口定义集合
     */
    List<AuthDefinition> selectDefinitionList(AuthDefinition definition);

    /**
     * 分页查询接口定义列表（含关联的参数列表和应用信息）
     * <p>
     * Page 由 Controller 侧 startPage()/startExport() 构造，LIMIT 与 COUNT 都交给
     * MyBatis-Plus 分页拦截器；参数列表与应用信息只对本页记录批量填充。
     * </p>
     *
     * @param page       分页参数（当前页、每页条数、排序）
     * @param definition 查询条件（支持按接口名称、接口路径模糊查询）
     * @return 分页结果，total 为满足条件的总行数
     */
    IPage<AuthDefinition> selectDefinitionPage(Page<AuthDefinition> page, AuthDefinition definition);

    /**
     * 新增接口定义（同步保存关联的参数列表）
     *
     * @param definition 接口定义信息
     * @return 受影响的行数
     */
    int insertDefinition(AuthDefinition definition);

    /**
     * 更新接口定义（先删旧参数再插新参数）
     *
     * @param definition 接口定义信息
     * @return 受影响的行数
     */
    int updateDefinition(AuthDefinition definition);

    /**
     * 批量删除接口定义（级联删除关联的参数）
     *
     * @param ids 需要删除的接口定义主键ID数组
     * @return 受影响的行数
     */
    int deleteDefinitionByIds(Long[] ids);

    /**
     * 删除单个接口定义（级联删除关联的参数）
     *
     * @param id 接口定义主键ID
     * @return 受影响的行数
     */
    int deleteDefinitionById(Long id);

    /**
     * 查询接口定义选择器列表（仅返回 id、apiName、definition，用于前端下拉选择）
     *
     * @param definition 查询条件（支持按应用ID筛选）
     * @return 接口定义集合（精简字段）
     */
    List<AuthDefinition> selectDefinitionOptions(AuthDefinition definition);
}