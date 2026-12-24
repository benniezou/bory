package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.ProjectRequirement;
import com.bory.pm.domain.dto.RequirementReviseDTO;
import com.bory.pm.domain.dto.RequirementSaveDTO;
import com.bory.pm.domain.vo.RequirementDetailVO;

/**
 * 项目需求服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IRequirementService
{
    /** 分页查询需求（项目 + 关键字/状态/类型过滤），同一需求编号多版本按版本号倒序 */
    IPage<ProjectRequirement> pageRequirements(Page<ProjectRequirement> page, ProjectRequirement query);

    /** 需求详情：当前行 + 同需求编号全部版本 */
    RequirementDetailVO getRequirementDetail(Long id);

    /** 新增需求：PM_REQUIREMENT 取号，version_no=1，状态取字典默认 DRAFT */
    Long createRequirement(RequirementSaveDTO dto);

    /** 修订需求：生成 version_no+1 新行，旧行置为已关闭（替代）状态，返回新行ID */
    Long reviseRequirement(Long id, RequirementReviseDTO dto);

    boolean updateRequirement(RequirementSaveDTO dto);

    boolean deleteRequirements(Long[] ids);
}
