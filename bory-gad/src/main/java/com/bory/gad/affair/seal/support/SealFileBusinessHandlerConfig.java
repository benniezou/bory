package com.bory.gad.affair.seal.support;

import com.bory.common.core.domain.model.LoginUser;
import com.bory.dms.config.FileProperties;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.constants.SealApplicationPermissions;
import com.bory.gad.affair.seal.constants.SealPermissions;
import com.bory.gad.affair.seal.mapper.SealApplicationDetailMapper;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;
import java.util.function.LongPredicate;

/**
 * 印章域统一文件业务适配器注册：业务存在性读印章表、单公司归属校验、附件读写权限按印章域权限码判定。
 */
@Configuration
public class SealFileBusinessHandlerConfig {

    private static final String[] VIEW_PERMISSIONS = {
            SealPermissions.LIST, SealPermissions.QUERY, SealPermissions.ADD, SealPermissions.EDIT,
            SealPermissions.STATUS, SealPermissions.REPORT,
            SealApplicationPermissions.LIST, SealApplicationPermissions.QUERY, SealApplicationPermissions.ADD,
            SealApplicationPermissions.EDIT, SealApplicationPermissions.CANCEL, SealApplicationPermissions.REGISTER,
            SealApplicationPermissions.START, SealApplicationPermissions.COMPLETE, SealApplicationPermissions.USAGE
    };

    private static final String[] MANAGE_SEAL_PERMISSIONS = {
            SealPermissions.ADD, SealPermissions.EDIT
    };

    private static final String[] MANAGE_APPLICATION_PERMISSIONS = {
            SealApplicationPermissions.ADD, SealApplicationPermissions.EDIT
    };

    private static final String[] MANAGE_USAGE_PERMISSIONS = {
            SealApplicationPermissions.USAGE, SealApplicationPermissions.REGISTER,
            SealApplicationPermissions.START, SealApplicationPermissions.COMPLETE,
            SealApplicationPermissions.EDIT
    };

    @Bean
    public FileBusinessHandler admSealFileBusinessHandler(SealMapper sealMapper,
                                                          FileProperties fileProperties) {
        return new SealBusinessHandler(SealApplicationConstants.FILE_BIZ_SEAL, fileProperties,
                businessId -> sealMapper.selectById(businessId) != null,
                MANAGE_SEAL_PERMISSIONS, VIEW_PERMISSIONS);
    }

    @Bean
    public FileBusinessHandler admSealApplicationFileBusinessHandler(SealApplicationMapper applicationMapper,
                                                                     FileProperties fileProperties) {
        return new SealBusinessHandler(SealApplicationConstants.FILE_BIZ_APPLICATION, fileProperties,
                businessId -> applicationMapper.selectById(businessId) != null,
                MANAGE_APPLICATION_PERMISSIONS, VIEW_PERMISSIONS);
    }

    @Bean
    public FileBusinessHandler admSealApplicationDetailFileBusinessHandler(SealApplicationDetailMapper detailMapper,
                                                                           FileProperties fileProperties) {
        return new SealBusinessHandler(SealApplicationConstants.FILE_BIZ_APPLICATION_DETAIL, fileProperties,
                businessId -> detailMapper.selectById(businessId) != null,
                MANAGE_APPLICATION_PERMISSIONS, VIEW_PERMISSIONS);
    }

    @Bean
    public FileBusinessHandler admSealUsageFileBusinessHandler(SealUsageRecordMapper usageMapper,
                                                               FileProperties fileProperties) {
        return new SealBusinessHandler(SealApplicationConstants.FILE_BIZ_USAGE, fileProperties,
                businessId -> usageMapper.selectById(businessId) != null,
                MANAGE_USAGE_PERMISSIONS, VIEW_PERMISSIONS);
    }

    private static final class SealBusinessHandler implements FileBusinessHandler {

        private final String businessType;

        private final FileProperties fileProperties;

        private final LongPredicate existence;

        private final String[] managePermissions;

        private final String[] viewPermissions;

        private SealBusinessHandler(String businessType, FileProperties fileProperties, LongPredicate existence,
                                    String[] managePermissions, String[] viewPermissions) {
            this.businessType = businessType;
            this.fileProperties = fileProperties;
            this.existence = existence;
            this.managePermissions = managePermissions;
            this.viewPermissions = viewPermissions;
        }

        @Override
        public String getBusinessType() {
            return businessType;
        }

        @Override
        public boolean exists(Long companyId, Long businessId) {
            return companyId != null && businessId != null && existence.test(businessId);
        }

        @Override
        public boolean belongsToCompany(Long companyId, Long businessId) {
            return companyId != null && businessId != null
                    && companyId.equals(fileProperties.getCompanyId())
                    && existence.test(businessId);
        }

        @Override
        public boolean canManageAttachment(Long userId, Long companyId, Long businessId) {
            return belongsToCompany(companyId, businessId) && hasAnyPermission(userId, managePermissions);
        }

        @Override
        public boolean canViewAttachment(Long userId, Long companyId, Long businessId) {
            return belongsToCompany(companyId, businessId) && hasAnyPermission(userId, viewPermissions);
        }

        private static boolean hasAnyPermission(Long userId, String[] requiredPermissions) {
            if (userId == null) {
                return false;
            }
            if (SecurityUtils.isAdmin(userId)) {
                return true;
            }
            try {
                LoginUser loginUser = SecurityUtils.getLoginUser();
                if (loginUser == null || !userId.equals(loginUser.getUserId())) {
                    return false;
                }
                Set<String> granted = loginUser.getPermissions();
                if (granted == null || granted.isEmpty()) {
                    return false;
                }
                for (String permission : requiredPermissions) {
                    if (SecurityUtils.hasPermi(granted, permission)) {
                        return true;
                    }
                }
                return false;
            } catch (RuntimeException e) {
                return false;
            }
        }
    }
}
