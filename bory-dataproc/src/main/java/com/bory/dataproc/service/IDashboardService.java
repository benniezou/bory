package com.bory.dataproc.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dataproc.domain.Dashboard;

/**
 * 看板登记Service接口
 * <p>
 * 定义看板信息的业务操作方法。记录看板编码、名称、终端绑定与首次链接地址，
 * 软删除由 is_deleted 承载。
 * </p>
 *
 * @author bory
 * @date 2026-10-02
 */
public interface IDashboardService
{
    /**
     * 根据ID查询看板信息
     *
     * @param id 看板主键ID
     * @return 看板信息
     */
    Dashboard selectDashboardById(Long id);

    /**
     * 查询看板列表
     *
     * @param dashboard 查询条件（支持按编码/名称模糊、公司/工厂/状态精确查询）
     * @return 看板集合
     */
    List<Dashboard> selectDashboardList(Dashboard dashboard);

    /**
     * 分页查询看板列表
     * <p>
     * Page 由 Controller 侧 startPage()/startExport() 构造，LIMIT 与 COUNT 都交给
     * MyBatis-Plus 分页拦截器；BaseController.getDataTable 只接受 IPage。
     * </p>
     *
     * @param page      分页参数（当前页、每页条数、排序）
     * @param dashboard 查询条件（支持按编码/名称模糊、公司/工厂/状态精确查询）
     * @return 分页结果，total 为满足条件的总行数
     */
    IPage<Dashboard> selectDashboardPage(Page<Dashboard> page, Dashboard dashboard);

    /**
     * 新增看板
     *
     * @param dashboard 看板信息
     * @return 受影响的行数
     */
    int insertDashboard(Dashboard dashboard);

    /**
     * 更新看板
     *
     * @param dashboard 看板信息
     * @return 受影响的行数
     */
    int updateDashboard(Dashboard dashboard);

    /**
     * 批量删除看板
     *
     * @param ids 需要删除的看板主键ID数组
     * @return 受影响的行数
     */
    int deleteDashboardByIds(Long[] ids);

    /**
     * 修改看板状态
     *
     * @param dashboard 包含 id 和 status 的看板信息
     * @return 受影响的行数
     */
    int changeStatus(Dashboard dashboard);
}