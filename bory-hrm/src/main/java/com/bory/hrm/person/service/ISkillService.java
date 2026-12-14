package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployeeSkill;
import com.bory.hrm.person.dto.HrmSkillDtos.SkillSaveDTO;
import com.bory.hrm.person.dto.HrmSkillDtos.SkillUpdateDTO;

/**
 * 员工技能服务（spec §4.2 hr_employee_skill）。
 * <p>
 * create 校验员工存在+本公司，skill_code/skill_name 必填，
 * verification_status 强制 PENDING、skill_status 默认 ACTIVE；
 * update 冻结 employeeId/skillCode 与全部核验列（verificationStatus/verifiedBy/verifiedTime
 * 不可手改），以稀疏条件更新落库（rows!=1 即拒绝）；
 * verify 走 Mapper.markVerified 三参盖章（id/companyId/operatorId，条件 PENDING，
 * rows!=1 即「技能已核验或不存在」——Ruling AD）；remove 物理删除（DDL 无 del_flag）。
 * 写路径均以 Long operatorId 为末参（Ruling U/L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface ISkillService
{
    /** 技能分页（本公司 + 可选 employeeId/skillCode/verificationStatus/skillStatus 过滤）。 */
    Page<HrEmployeeSkill> selectPage(Page<HrEmployeeSkill> page, HrEmployeeSkill query);

    /** 技能详情（校验公司归属）。 */
    HrEmployeeSkill getInfo(Long id);

    /** 新建技能（员工校验 → 落库，核验 PENDING、技能默认 ACTIVE）。 */
    HrEmployeeSkill create(SkillSaveDTO dto, Long operatorId);

    /** 修改技能（冻结 employeeId/skillCode 与核验列；稀疏条件更新 rows==1）。 */
    HrEmployeeSkill update(SkillUpdateDTO dto, Long operatorId);

    /** 删除技能（物理删除，DDL 无逻辑删除列）。 */
    void remove(Long id, Long operatorId);

    /**
     * 核验技能（PENDING → VERIFIED，服务端盖 verifiedBy/verifiedTime）：
     * 预检已核验直接拒绝；markVerified rows!=1 抛「技能已核验或不存在」。
     */
    void verify(Long skillId, Long operatorId);
}
