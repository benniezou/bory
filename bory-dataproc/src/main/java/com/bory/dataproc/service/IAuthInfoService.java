package com.bory.dataproc.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dataproc.domain.AuthInfo;

/**
 * 应用信息Service接口
 * <p>
 * 定义应用信息的业务操作方法，包括 CRUD、级联删除和选择器查询。
 * 删除应用时会级联删除关联的接口定义和接口参数。
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
public interface IAuthInfoService 
{
    /**
     * 根据ID查询应用信息（含关联的公司信息）
     * 
     * @param id 应用主键ID
     * @return 应用信息
     */
    public AuthInfo selectApiAppById(Long id);
    /**
     * 根据ID查询应用信息（含关联的公司信息）
     *
     * @param ids 应用主键ID
     * @return 应用信息
     */
    public List<AuthInfo> selectApiAppByIds(List<Long> ids);

    /**
     * 查询应用信息列表（含关联公司信息和创建人/更新人信息）
     * @param apps 查询条件（支持按应用名称模糊查询、按公司ID精确查询）
     * @return 应用信息集合
     */
    public List<AuthInfo> selectApiAppList(AuthInfo apps);

    /**
     * 查询应用信息列表（分页，含关联公司信息和创建人/更新人信息）
     * <p>
     * 全仓分页口径已统一为 MyBatis-Plus 的 IPage：Page 由 Controller 侧的
     * startPage()（列表）/ startExport()（导出）构造并传入，LIMIT 与 COUNT 都由
     * 分页拦截器生成，所以这里返回 IPage 而不是 List——BaseController.getDataTable
     * 只接受 IPage，List 形态的老签名（PageHelper 线程变量时代）已随迁移删除。
     * </p>
     *
     * @param page 分页参数（当前页、每页条数、排序）
     * @param apps 查询条件（支持按应用名称模糊查询、按公司ID精确查询）
     * @return 分页结果，total 为满足条件的总行数
     */
    public IPage<AuthInfo> selectApiAppPage(Page<AuthInfo> page, AuthInfo apps);

    /**
     * 新增应用信息
     * 
     * @param apps 应用信息
     * @return 受影响的行数
     */
    public int insertApiApp(AuthInfo apps);

    /**
     * 修改应用信息
     * 
     * @param apps 应用信息
     * @return 受影响的行数
     */
    public int updateApiApp(AuthInfo apps);

    /**
     * 批量删除应用信息（级联删除关联的接口定义和参数）
     * 
     * @param ids 需要删除的应用主键ID数组
     * @return 受影响的行数
     */
    public int deleteApiAppByIds(Long[] ids);

    /**
     * 删除单个应用信息（级联删除关联的接口定义和参数）
     * 
     * @param id 应用主键ID
     * @return 受影响的行数
     */
    public int deleteApiAppById(Long id);

    /**
     * 查询应用信息选择器列表（仅返回 id、appName、appKey，用于前端下拉选择）
     *
     * @param apps 查询条件（支持按公司ID筛选）
     * @return 应用信息集合（精简字段）
     */
    public List<AuthInfo> selectApiAppOptions(AuthInfo apps);
}
