package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectRequirement;
import com.bory.pm.domain.dto.PmRequirementReviseDTO;
import com.bory.pm.domain.dto.PmRequirementSaveDTO;
import com.bory.pm.domain.vo.PmRequirementDetailVO;

/**
 * 项目需求服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmRequirementService
{
    /** 分页查询需求（项目 + 关键字/状态/类型过滤），同一需求编号多版本按版本号倒序 */
    IPage<PmProjectRequirement> pageRequirements(Page<PmProjectRequirement> page, PmProjectRequirement query);

    /** 需求详情：当前行 + 同需求编号全部版本 */
    PmRequirementDetailVO getRequirementDetail(Long id);

    /** 新增需求：PM_REQUIREMENT 取号，version_no=1，状态取字典默认 DRAFT */
    Long createRequirement(PmRequirementSaveDTO dto);

    /** 修订需求：生成 version_no+1 新行，旧行置为已关闭（替代）状态，返回新行ID */
    Long reviseRequirement(Long id, PmRequirementReviseDTO dto);

    boolean updateRequirement(PmRequirementSaveDTO dto);

    boolean deleteRequirements(Long[] ids);
}
