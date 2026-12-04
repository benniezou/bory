package com.bory.dataproc.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dataproc.domain.AuthParam;

/**
 * 接口参数Service接口
 * <p>
 * 定义接口参数的业务操作方法，包括基本的 CRUD。
 * 参数的增删通常由接口定义的保存/更新操作级联触发，也可独立操作。
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
public interface IAuthParamService 
{
    /**
     * 根据ID查询接口参数
     * 
     * @param id 接口参数主键ID
     * @return 接口参数
     */
    public AuthParam selectApiParamById(Long id);

    /**
     * 查询接口参数列表（支持按接口定义ID筛选）
     * 
     * @param apiParam 查询条件
     * @return 接口参数集合
     */
    public List<AuthParam> selectApiParamList(AuthParam apiParam);

    /**
     * 分页查询接口参数列表（与不分页共用同一套筛选条件）
     * <p>
     * Page 由 Controller 侧 startPage()/startExport() 构造，LIMIT 与 COUNT 都交给
     * MyBatis-Plus 分页拦截器；BaseController.getDataTable 只接受 IPage。
     * </p>
     *
     * @param page     分页参数（当前页、每页条数、排序）
     * @param apiParam 查询条件（支持按接口定义ID筛选）
     * @return 分页结果，total 为满足条件的总行数
     */
    public IPage<AuthParam> selectApiParamPage(Page<AuthParam> page, AuthParam apiParam);

    /**
     * 新增接口参数
     * 
     * @param apiParam 接口参数
     * @return 受影响的行数
     */
    public int insertApiParam(AuthParam apiParam);

    /**
     * 修改接口参数
     * 
     * @param apiParam 接口参数
     * @return 受影响的行数
     */
    public int updateApiParam(AuthParam apiParam);

    /**
     * 批量删除接口参数
     * 
     * @param ids 需要删除的接口参数主键ID数组
     * @return 受影响的行数
     */
    public int deleteApiParamByIds(Long[] ids);

    /**
     * 删除单个接口参数
     * 
     * @param id 接口参数主键ID
     * @return 受影响的行数
     */
    public int deleteApiParamById(Long id);
}
