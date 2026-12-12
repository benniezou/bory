package com.bory.dataproc.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.mapper.DashboardMapper;
import com.bory.dataproc.domain.Dashboard;
import com.bory.dataproc.service.IDashboardService;

/**
 * 看板登记Service业务层处理
 * <p>
 * 单表 CRUD 全走 MyBatis-Plus BaseMapper；创建人/更新人的 ID 与姓名快照
 * 在写入时由当前登录用户填充，审计时间列由库端默认值与 on update 维护。
 * </p>
 *
 * @author bory
 * @date 2026-10-02
 */
@Service
public class DashboardServiceImpl implements IDashboardService
{
    @Autowired
    private DashboardMapper dashboardMapper;

    @Override
    public Dashboard selectDashboardById(Long id)
    {
        return dashboardMapper.selectById(id);
    }

    @Override
    public List<Dashboard> selectDashboardList(Dashboard dashboard)
    {
        return dashboardMapper.selectList(dashboardWrapper(dashboard));
    }

    /**
     * 分页查询看板，条件与 {@link #selectDashboardList(Dashboard)} 同源
     *
     * @param page      分页参数
     * @param dashboard 查询条件
     * @return 分页结果
     */
    @Override
    public IPage<Dashboard> selectDashboardPage(Page<Dashboard> page, Dashboard dashboard)
    {
        return dashboardMapper.selectPage(page, dashboardWrapper(dashboard));
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private QueryWrapper<Dashboard> dashboardWrapper(Dashboard dashboard)
    {
        return new QueryWrapper<Dashboard>()
                .eq(dashboard.getId() != null, "id", dashboard.getId())
                .eq(dashboard.getCompanyId() != null, "company_id", dashboard.getCompanyId())
                .eq(dashboard.getFactoryId() != null, "factory_id", dashboard.getFactoryId())
                .eq(StringUtils.isNotEmpty(dashboard.getPlantCode()), "plant_code", dashboard.getPlantCode())
                .like(StringUtils.isNotEmpty(dashboard.getCode()), "code", dashboard.getCode())
                .like(StringUtils.isNotEmpty(dashboard.getName()), "name", dashboard.getName())
                .eq(StringUtils.isNotEmpty(dashboard.getStatus()), "status", dashboard.getStatus());
    }

    @Override
    public int insertDashboard(Dashboard dashboard)
    {
        dashboard.setCreateBy(SecurityUtils.getUserId());
        dashboard.setCreateName(currentUserName());
        dashboard.setUpdateBy(SecurityUtils.getUserId());
        dashboard.setUpdateName(currentUserName());
        return dashboardMapper.insert(dashboard);
    }

    @Override
    public int updateDashboard(Dashboard dashboard)
    {
        dashboard.setUpdateBy(SecurityUtils.getUserId());
        dashboard.setUpdateName(currentUserName());
        return dashboardMapper.updateById(dashboard);
    }

    @Override
    public int deleteDashboardByIds(Long[] ids)
    {
        return dashboardMapper.deleteByIds(List.of(ids));
    }

    @Override
    public int changeStatus(Dashboard dashboard)
    {
        if (dashboard.getId() == null || StringUtils.isEmpty(dashboard.getStatus()))
        {
            throw new ServiceException("看板ID和状态不能为空");
        }
        Dashboard update = new Dashboard();
        update.setId(dashboard.getId());
        update.setStatus(dashboard.getStatus());
        update.setUpdateBy(SecurityUtils.getUserId());
        update.setUpdateName(currentUserName());
        return dashboardMapper.updateById(update);
    }

    /** 当前登录用户的中文姓名快照（create_name / update_name） */
    private String currentUserName()
    {
        return SecurityUtils.getLoginUser().getUser().getCnName();
    }
}