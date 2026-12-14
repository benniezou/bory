package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.HrEmployee;
import com.bory.hrm.person.dto.HrmPersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.vo.EmployeeVo;

/**
 * 员工身份主档服务（spec §5.3）。
 * <p>
 * 读路径一律返回 {@link EmployeeVo}（无账号字段、无 idNoHmac、无 idNoEncrypted 原文，
 * 证件号仅回显掩码——Ruling S）；公司归属统一来自 HrmCompanyContext；
 * 工号由 HrmNoSequenceService 按 personCategory 取号，证件号 HMAC 由 HrmIdHmacSupport 计算。
 * operatorId 由 Controller 从登录态取，必填（Ruling L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IEmployeeService
{
    /** 员工分页（本公司 + 可选 employeeName/employeeNo 模糊、personCategory/employeeStatus 精确）。 */
    Page<EmployeeVo> selectPage(Page<HrEmployee> page, HrEmployee query);

    /** 员工详情（校验公司归属，返回脱敏 VO）。 */
    EmployeeVo getInfo(Long id);

    /** 建档：校验人员类别 → 分类取号 → 计算证件 HMAC → 落库（重复证件号翻译为业务异常）。 */
    EmployeeVo create(EmployeeSaveDTO dto, Long operatorId);

    /** 修改：白名单字段覆写，employeeNo/personCategory 沿用库中原值；证件变化时重算 HMAC。 */
    EmployeeVo update(EmployeeSaveDTO dto, Long operatorId);

    /**
     * 逻辑删除（仅删除主档本身）。
     * <p>「无 ACTIVE 用工关系」校验由 Task 8 引入 HrEmploymentMapper 后显式回补（Ruling R）。</p>
     */
    void remove(Long id, Long operatorId);
}
