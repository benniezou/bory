package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.ProjectPrototype;
import com.bory.pm.domain.dto.PrototypeSaveDTO;
import com.bory.pm.domain.dto.PrototypeTestStatusDTO;
import java.util.List;

/**
 * 项目样品试制服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPrototypeService
{
    /** 分页查询试制记录（项目 + 测试状态 + 试制编号关键字） */
    IPage<ProjectPrototype> pagePrototypes(Page<ProjectPrototype> page, ProjectPrototype query);

    ProjectPrototype getPrototype(Long id);

    /** 项目全部试制记录，按轮次升序 */
    List<ProjectPrototype> listProjectPrototypes(Long projectId);

    /** 新增试制：PM_PROTOTYPE 取号，轮次 = 项目已有最大轮次 + 1 */
    Long createPrototype(PrototypeSaveDTO dto);

    boolean updatePrototype(PrototypeSaveDTO dto);

    boolean deletePrototypes(Long[] ids);

    /** 推进测试状态 erp_pm_prototype_test_status */
    boolean updateTestStatus(Long id, PrototypeTestStatusDTO dto);
}
