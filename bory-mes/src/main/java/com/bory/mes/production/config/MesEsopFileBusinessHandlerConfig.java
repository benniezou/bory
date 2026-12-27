package com.bory.mes.production.config;

import java.util.Set;
import java.util.function.LongPredicate;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.utils.SecurityUtils;
import com.bory.dms.config.FileProperties;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.mes.production.domain.MesEsopEvidence;
import com.bory.mes.production.mapper.MesEsopEvidenceMapper;
import com.bory.mes.production.service.esop.EsopConstants;

/**
 * ESOP 证据附件 DMS 业务适配器注册（sys_file_business_type=ESOP_EVIDENCE，种子见
 * sql/migration/20261228_esop_v1_seed.sql §5）。
 * <p>
 * 存在性=mes_esop_evidence 行存在（businessId 传证据行 id）；附件管理权限=证据上传、
 * 查看权限=执行列表/证据复核（现场可回看证据）。
 * 依赖边 bory-mes→bory-dms 已登记 /tmp/bory-sop-dev/ratchet-needs.md（棘轮白名单需同步，
 * 本次验证走 mes 单测 + admin 编译不受影响）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Configuration
public class MesEsopFileBusinessHandlerConfig
{
    private static final String[] VIEW_PERMISSIONS = {
            "mes:esop:execution:list", "mes:esop:evidence:review", "mes:esop:exception:list"
    };

    private static final String[] MANAGE_PERMISSIONS = {
            "mes:esop:evidence:upload"
    };

    @Bean
    public FileBusinessHandler mesEsopEvidenceFileBusinessHandler(MesEsopEvidenceMapper evidenceMapper,
            FileProperties fileProperties)
    {
        return new EsopEvidenceHandler(EsopConstants.FILE_BUSINESS_TYPE_EVIDENCE, fileProperties,
                businessId -> evidenceMapper.selectCount(new LambdaQueryWrapper<MesEsopEvidence>()
                        .eq(MesEsopEvidence::getId, businessId)) > 0);
    }

    private static final class EsopEvidenceHandler implements FileBusinessHandler
    {
        private final String businessType;
        private final FileProperties fileProperties;
        private final LongPredicate existence;

        private EsopEvidenceHandler(String businessType, FileProperties fileProperties, LongPredicate existence)
        {
            this.businessType = businessType;
            this.fileProperties = fileProperties;
            this.existence = existence;
        }

        @Override
        public String getBusinessType()
        {
            return businessType;
        }

        @Override
        public boolean exists(Long companyId, Long businessId)
        {
            return companyId != null && businessId != null && existence.test(businessId);
        }

        @Override
        public boolean belongsToCompany(Long companyId, Long businessId)
        {
            return companyId != null && businessId != null
                    && companyId.equals(fileProperties.getCompanyId())
                    && existence.test(businessId);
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
