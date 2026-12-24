package com.bory.hrm.person.support;

import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.bory.common.core.domain.model.LoginUser;
import com.bory.dms.config.FileProperties;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.common.utils.SecurityUtils;
import com.bory.hrm.person.mapper.EmployeeMapper;

/**
 * 员工主档统一文件业务适配器注册：业务存在性读 hr_employee、单公司归属校验、
 * 附件读写权限按员工/扩展资料权限码判定。
 */
@Configuration
public class HrmEmployeeFileBusinessHandlerConfig
{
    private static final String[] VIEW_PERMISSIONS = {
            "hrm:employee:list", "hrm:employee:query", "hrm:employee:add", "hrm:employee:edit",
            "hrm:employee-extension:query", "hrm:employee-extension:edit"
    };

    private static final String[] MANAGE_PERMISSIONS = {
            "hrm:employee:add", "hrm:employee:edit"
    };

    @Bean
    public FileBusinessHandler hrmEmployeeFileBusinessHandler(EmployeeMapper employeeMapper,
                                                              FileProperties fileProperties)
    {
        return new HrmEmployeeBusinessHandler(fileProperties, employeeMapper);
    }

    private static final class HrmEmployeeBusinessHandler implements FileBusinessHandler
    {
        private final FileProperties fileProperties;

        private final EmployeeMapper employeeMapper;

        private HrmEmployeeBusinessHandler(FileProperties fileProperties, EmployeeMapper employeeMapper)
        {
            this.fileProperties = fileProperties;
            this.employeeMapper = employeeMapper;
        }

        @Override
        public String getBusinessType()
        {
            return EmployeePhotoSupport.BUSINESS_TYPE;
        }

        @Override
        public boolean exists(Long companyId, Long businessId)
        {
            return companyId != null && businessId != null && employeeMapper.selectById(businessId) != null;
        }

        @Override
        public boolean belongsToCompany(Long companyId, Long businessId)
        {
            return companyId != null && businessId != null
                    && companyId.equals(fileProperties.getCompanyId())
                    && employeeMapper.selectById(businessId) != null;
        }

        @Override
        public boolean canManageAttachment(Long userId, Long companyId, Long businessId)
        {
            return belongsToCompany(companyId, businessId) && hasAnyPermission(userId, MANAGE_PERMISSIONS);
        }

        @Override
        public boolean canViewAttachment(Long userId, Long companyId, Long businessId)
        {
            return belongsToCompany(companyId, businessId) && hasAnyPermission(userId, VIEW_PERMISSIONS);
        }

        private static boolean hasAnyPermission(Long userId, String[] requiredPermissions)
        {
            if (userId == null)
            {
                return false;
            }
            if (SecurityUtils.isAdmin(userId))
            {
                return true;
            }
            try
            {
                LoginUser loginUser = SecurityUtils.getLoginUser();
                if (loginUser == null || !userId.equals(loginUser.getUserId()))
                {
                    return false;
                }
                Set<String> granted = loginUser.getPermissions();
                if (granted == null || granted.isEmpty())
                {
                    return false;
                }
                for (String permission : requiredPermissions)
                {
                    if (SecurityUtils.hasPermi(granted, permission))
                    {
                        return true;
                    }
                }
                return false;
            }
            catch (RuntimeException e)
            {
                return false;
            }
        }
    }
}
