package com.bory.crm.common.support;

import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.service.IEmployeeService;
import com.bory.hrm.person.vo.EmployeeVo;

/**
 * HRM 员工主档适配：CRM 仅读校验员工存在且为 ACTIVE。
 */
@Component
public class HrmEmployeeValidator implements CrmEmployeeValidator
{
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final IEmployeeService employeeService;

    public HrmEmployeeValidator(IEmployeeService employeeService)
    {
        this.employeeService = employeeService;
    }

    @Override
    public void requireActiveEmployee(Long employeeId, String label)
    {
        if (employeeId == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        EmployeeVo employee;
        try
        {
            employee = employeeService.getInfo(employeeId);
        }
        catch (RuntimeException e)
        {
            throw new ServiceException(label + "不存在或无效");
        }
        if (employee == null || !STATUS_ACTIVE.equals(employee.getEmployeeStatus()))
        {
            throw new ServiceException(label + "必须是有效员工");
        }
    }
}
