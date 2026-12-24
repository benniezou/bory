package com.bory.hrm.person.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.hrm.person.domain.Employee;
import com.bory.hrm.person.dto.PersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.vo.EmployeeVo;

/**
 * 员工统一身份主档服务（spec §5.3）。
 * <p>
 * 员工主档全局唯一（hr_employee 不再按公司隔离），读路径一律返回 {@link EmployeeVo}
 * （无账号字段、无 idNoHmac、无 idNoEncrypted 原文，证件号与银行账号仅回显掩码——Ruling S/Q）；
 * 详情聚合主档 + hr_employee_extension 扩展资料一次返回，扩展资料不单独分页展示；
 * 工号由 NoSequenceService 按 personCategory 全局取号；照片走统一文件模块
 * （HRM_EMPLOYEE / EMPLOYEE_PHOTO）在同一事务内绑定/解绑。
 * operatorId 由 Controller 从登录态取，必填（Ruling L）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public interface IEmployeeService
{
    /** 员工分页（全局 + 可选 employeeName/code 模糊、personCategory/employeeStatus 精确；列表只返回主档）。 */
    Page<EmployeeVo> selectPage(Page<Employee> page, Employee query);

    /** 员工详情（聚合返回主档 + 扩展资料脱敏 VO）。 */
    EmployeeVo getInfo(Long id);

    /** 建档：校验人员类别 → 分类全局取号 → 落主档 + 扩展 + 照片绑定（重复证件号翻译为业务异常）。 */
    EmployeeVo create(EmployeeSaveDTO dto, Long operatorId);

    /** 修改：主档白名单字段覆写，code/personCategory 沿用库中原值；合并保存扩展资料并同步照片绑定。 */
    EmployeeVo update(EmployeeSaveDTO dto, Long operatorId);

    /**
     * 逻辑删除主档（同时逻辑删除扩展资料并解绑员工照片）。
     * <p>存在 ACTIVE 用工关系时拒绝删除（先经 endEmployment 结束用工关系）。</p>
     */
    void remove(Long id, Long operatorId);
}
