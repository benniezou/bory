package com.bory.sop.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.vo.SopStandardVO;

/**
 * SOP 主档服务（§3.1.2）：编号走编码中心、X10 主档状态与版本状态分列。
 */
public interface ISopMasterService
{
    IPage<SopStandardVO> page(SopMaster query, int pageNum, int pageSize);

    SopMaster getInfo(Long id);

    /** 新建主档并自动创建首个 DRAFT 版本（version_seq=1）。 */
    Long create(SopMaster master, Long operatorId);

    void update(SopMaster master, Long operatorId);

    /** 主档停用/启用/归档（只表达文件停用，绝不联动版本状态，X10/FE-08 J06）。 */
    void changeStatus(Long id, String status, Long operatorId);
}
