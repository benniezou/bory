package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectClosure;
import com.bory.pm.domain.dto.PmClosureSaveDTO;
import com.bory.pm.domain.vo.PmClosureCheckVO;

/**
 * 项目严格结项服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmClosureService
{
    /** 实时执行结项五项硬性检查，不落库 */
    PmClosureCheckVO check(Long projectId);

    /**
     * 执行结项：事务内重新检查，通过则落 CLOSED 记录并关闭项目；
     * 不通过则落 REJECTED 留痕记录并抛出失败原因。
     */
    PmProjectClosure close(Long projectId, PmClosureSaveDTO dto);

    /** 管理员重开已结项项目，必须给出原因 */
    boolean reopen(Long projectId, String reason);

    PmProjectClosure getLatestClosure(Long projectId);

    IPage<PmProjectClosure> pageClosures(Page<PmProjectClosure> page, PmProjectClosure query);
}
