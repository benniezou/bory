package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectPrototype;
import com.bory.pm.domain.dto.PmPrototypeSaveDTO;
import com.bory.pm.domain.dto.PmPrototypeTestStatusDTO;
import java.util.List;

/**
 * 项目样品试制服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmPrototypeService
{
    /** 分页查询试制记录（项目 + 测试状态 + 试制编号关键字） */
    IPage<PmProjectPrototype> pagePrototypes(Page<PmProjectPrototype> page, PmProjectPrototype query);

    PmProjectPrototype getPrototype(Long id);

    /** 项目全部试制记录，按轮次升序 */
    List<PmProjectPrototype> listProjectPrototypes(Long projectId);

    /** 新增试制：PM_PROTOTYPE 取号，轮次 = 项目已有最大轮次 + 1 */
    Long createPrototype(PmPrototypeSaveDTO dto);

    boolean updatePrototype(PmPrototypeSaveDTO dto);

    boolean deletePrototypes(Long[] ids);

    /** 推进测试状态 erp_pm_prototype_test_status */
    boolean updateTestStatus(Long id, PmPrototypeTestStatusDTO dto);
}
