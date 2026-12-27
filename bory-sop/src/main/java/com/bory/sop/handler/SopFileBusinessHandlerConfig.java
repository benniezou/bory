package com.bory.sop.handler;

import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.utils.SecurityUtils;
import com.bory.dms.config.FileProperties;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.support.SopConstants;

/**
 * SOP 文件业务适配器注册（DMS SPI，惯例 §4）：
 * <ul>
 *   <li>SOP_STANDARD——主档级参考资料附件（businessId=sop_master.id）；</li>
 *   <li>SOP_VERSION——版本步骤资料（businessId=sop_version.id，file_id 由 sop_media 引用）。</li>
 * </ul>
 * T-01 单公司口径：SOP 表无 company_id，归属校验以部署公司（FileProperties.companyId）为锚，
 * 业务存在性以本模块表为准。附件查看沿用 sop:standard:query，维护沿用 sop:standard:edit。
 */
@Configuration
public class SopFileBusinessHandlerConfig
{
    private static final String[] VIEW_PERMISSIONS = { "sop:standard:query", "sop:standard:list" };
    private static final String[] MANAGE_PERMISSIONS = { "sop:standard:edit", "sop:standard:add" };

    @Bean
    public FileBusinessHandler sopStandardFileBusinessHandler(SopMasterMapper masterMapper,
            FileProperties fileProperties)
    {
        return new SopFileBusinessHandler(fileProperties, SopConstants.FILE_BUSINESS_STANDARD)
        {
            @Override
            protected boolean businessExists(Long businessId)
            {
                SopMaster master = masterMapper.selectById(businessId);
                return master != null;
            }
        };
    }

    @Bean
    public FileBusinessHandler sopVersionFileBusinessHandler(SopVersionMapper versionMapper,
            SopMasterMapper masterMapper, FileProperties fileProperties)
    {
        return new SopFileBusinessHandler(fileProperties, SopConstants.FILE_BUSINESS_VERSION)
        {
            @Override
            protected boolean businessExists(Long businessId)
            {
                SopVersion version = versionMapper.selectById(businessId);
                return version != null && masterMapper.selectById(version.getSopId()) != null;
            }
        };
    }

    private abstract static class SopFileBusinessHandler implements FileBusinessHandler
    {
        private final FileProperties fileProperties;
        private final String businessType;

        private SopFileBusinessHandler(FileProperties fileProperties, String businessType)
        {
            this.fileProperties = fileProperties;
            this.businessType = businessType;
        }

        protected abstract boolean businessExists(Long businessId);

        /** T-01：单公司部署，锚定平台配置公司。 */
        private Long anchorCompanyId()
        {
            return fileProperties.getCompanyId();
        }

        @Override
        public String getBusinessType()
        {
            return businessType;
        }

        @Override
        public boolean exists(Long companyId, Long businessId)
        {
            return companyId != null && businessId != null && companyId.equals(anchorCompanyId())
                    && businessExists(businessId);
        }

        @Override
        public boolean belongsToCompany(Long companyId, Long businessId)
        {
            return exists(companyId, businessId);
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
