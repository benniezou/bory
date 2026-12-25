package com.bory.crm.common.file;

import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.dms.config.FileProperties;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.common.utils.SecurityUtils;
import com.bory.crm.contract.domain.CrmContract;
import com.bory.crm.contract.domain.CrmContractChange;
import com.bory.crm.contract.mapper.CrmContractChangeMapper;
import com.bory.crm.contract.mapper.CrmContractMapper;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.followup.domain.CrmCustomerActivity;
import com.bory.crm.followup.domain.CrmFollowupPlan;
import com.bory.crm.followup.mapper.CrmCustomerActivityMapper;
import com.bory.crm.followup.mapper.CrmFollowupPlanMapper;
import com.bory.crm.invoice.domain.CrmInvoiceApplication;
import com.bory.crm.invoice.mapper.CrmInvoiceApplicationMapper;
import com.bory.crm.quote.domain.CrmQuote;
import com.bory.crm.quote.domain.CrmQuoteVersion;
import com.bory.crm.quote.mapper.CrmQuoteMapper;
import com.bory.crm.quote.mapper.CrmQuoteVersionMapper;
import com.bory.crm.receivable.domain.CrmCollectionFollowup;
import com.bory.crm.receivable.domain.CrmPaymentRecord;
import com.bory.crm.receivable.domain.CrmReceivablePlan;
import com.bory.crm.receivable.domain.CrmReceivablePlanAdjustment;
import com.bory.crm.receivable.mapper.CrmCollectionFollowupMapper;
import com.bory.crm.receivable.mapper.CrmPaymentRecordMapper;
import com.bory.crm.receivable.mapper.CrmReceivablePlanAdjustmentMapper;
import com.bory.crm.receivable.mapper.CrmReceivablePlanMapper;
import com.bory.crm.service.domain.CrmServiceTicket;
import com.bory.crm.service.mapper.CrmServiceTicketMapper;

/**
 * CRM 统一文件业务适配器注册：业务存在性与公司归属读 crm_* 主表，
 * 附件读写沿用各业务模块的查询与维护权限码。
 */
@Configuration
public class CrmFileBusinessHandlerConfig
{
    public static final String BUSINESS_TYPE_CUSTOMER = "CRM_CUSTOMER";
    public static final String BUSINESS_TYPE_FOLLOWUP_PLAN = "CRM_FOLLOWUP_PLAN";
    public static final String BUSINESS_TYPE_CUSTOMER_ACTIVITY = "CRM_CUSTOMER_ACTIVITY";
    public static final String BUSINESS_TYPE_QUOTE = "CRM_QUOTE";
    public static final String BUSINESS_TYPE_QUOTE_VERSION = "CRM_QUOTE_VERSION";
    public static final String BUSINESS_TYPE_CONTRACT = "CRM_CONTRACT";
    public static final String BUSINESS_TYPE_CONTRACT_CHANGE = "CRM_CONTRACT_CHANGE";
    public static final String BUSINESS_TYPE_RECEIVABLE_PLAN = "CRM_RECEIVABLE_PLAN";
    public static final String BUSINESS_TYPE_RECEIVABLE_ADJUSTMENT = "CRM_RECEIVABLE_ADJUSTMENT";
    public static final String BUSINESS_TYPE_PAYMENT = "CRM_PAYMENT";
    public static final String BUSINESS_TYPE_COLLECTION_FOLLOWUP = "CRM_COLLECTION_FOLLOWUP";
    public static final String BUSINESS_TYPE_INVOICE_APPLICATION = "CRM_INVOICE_APPLICATION";
    public static final String BUSINESS_TYPE_SERVICE_TICKET = "CRM_SERVICE_TICKET";

    private static final String[] VIEW_PERMISSIONS = { "crm:customer:list" };
    private static final String[] MANAGE_PERMISSIONS = { "crm:customer:add", "crm:customer:edit" };

    private static final String[] QUOTE_VIEW_PERMISSIONS = { "crm:quote:list" };
    private static final String[] QUOTE_MANAGE_PERMISSIONS = { "crm:quote:submit" };
    private static final String[] CONTRACT_VIEW_PERMISSIONS = { "crm:contract:list" };
    private static final String[] CONTRACT_MANAGE_PERMISSIONS = { "crm:contract:add", "crm:contract:edit" };
    private static final String[] CONTRACT_CHANGE_MANAGE_PERMISSIONS = { "crm:contract:change" };
    private static final String[] RECEIVABLE_VIEW_PERMISSIONS = { "crm:receivable:list" };
    private static final String[] RECEIVABLE_MANAGE_PERMISSIONS = { "crm:receivable:adjust" };
    private static final String[] RECEIVABLE_LIST_MANAGE_PERMISSIONS = { "crm:receivable:list" };
    private static final String[] INVOICE_VIEW_PERMISSIONS = { "crm:invoice:list" };
    private static final String[] INVOICE_MANAGE_PERMISSIONS = { "crm:invoice:list" };
    private static final String[] SERVICE_VIEW_PERMISSIONS = { "crm:service:list" };
    private static final String[] SERVICE_MANAGE_PERMISSIONS = { "crm:service:process" };

    @Bean
    public FileBusinessHandler crmCustomerFileBusinessHandler(CrmCustomerMapper customerMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_CUSTOMER)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmCustomer customer = customerMapper.selectById(businessId);
                return customer == null ? null : customer.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmFollowupPlanFileBusinessHandler(CrmFollowupPlanMapper planMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_FOLLOWUP_PLAN)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmFollowupPlan plan = planMapper.selectById(businessId);
                return plan == null ? null : plan.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmCustomerActivityFileBusinessHandler(CrmCustomerActivityMapper activityMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_CUSTOMER_ACTIVITY)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmCustomerActivity activity = activityMapper.selectById(businessId);
                return activity == null ? null : activity.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmQuoteFileBusinessHandler(CrmQuoteMapper quoteMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_QUOTE,
                QUOTE_VIEW_PERMISSIONS, QUOTE_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmQuote quote = quoteMapper.selectById(businessId);
                return quote == null ? null : quote.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmQuoteVersionFileBusinessHandler(CrmQuoteVersionMapper versionMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_QUOTE_VERSION,
                QUOTE_VIEW_PERMISSIONS, QUOTE_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmQuoteVersion version = versionMapper.selectById(businessId);
                return version == null ? null : version.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmContractFileBusinessHandler(CrmContractMapper contractMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_CONTRACT,
                CONTRACT_VIEW_PERMISSIONS, CONTRACT_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmContract contract = contractMapper.selectById(businessId);
                return contract == null ? null : contract.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmContractChangeFileBusinessHandler(CrmContractChangeMapper changeMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_CONTRACT_CHANGE,
                CONTRACT_VIEW_PERMISSIONS, CONTRACT_CHANGE_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmContractChange change = changeMapper.selectById(businessId);
                return change == null ? null : change.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmReceivablePlanFileBusinessHandler(CrmReceivablePlanMapper planMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_RECEIVABLE_PLAN,
                RECEIVABLE_VIEW_PERMISSIONS, RECEIVABLE_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmReceivablePlan plan = planMapper.selectById(businessId);
                return plan == null ? null : plan.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmReceivableAdjustmentFileBusinessHandler(
            CrmReceivablePlanAdjustmentMapper adjustmentMapper, FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_RECEIVABLE_ADJUSTMENT,
                RECEIVABLE_VIEW_PERMISSIONS, RECEIVABLE_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmReceivablePlanAdjustment adjustment = adjustmentMapper.selectById(businessId);
                return adjustment == null ? null : adjustment.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmPaymentFileBusinessHandler(CrmPaymentRecordMapper paymentMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_PAYMENT,
                RECEIVABLE_VIEW_PERMISSIONS, RECEIVABLE_LIST_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmPaymentRecord payment = paymentMapper.selectById(businessId);
                return payment == null ? null : payment.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmCollectionFollowupFileBusinessHandler(
            CrmCollectionFollowupMapper followupMapper, FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_COLLECTION_FOLLOWUP,
                RECEIVABLE_VIEW_PERMISSIONS, RECEIVABLE_LIST_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmCollectionFollowup followup = followupMapper.selectById(businessId);
                return followup == null ? null : followup.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmInvoiceApplicationFileBusinessHandler(
            CrmInvoiceApplicationMapper applicationMapper, FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_INVOICE_APPLICATION,
                INVOICE_VIEW_PERMISSIONS, INVOICE_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmInvoiceApplication application = applicationMapper.selectById(businessId);
                return application == null ? null : application.getCompanyId();
            }
        };
    }

    @Bean
    public FileBusinessHandler crmServiceTicketFileBusinessHandler(CrmServiceTicketMapper ticketMapper,
            FileProperties fileProperties)
    {
        return new CrmFileBusinessHandler(fileProperties, BUSINESS_TYPE_SERVICE_TICKET,
                SERVICE_VIEW_PERMISSIONS, SERVICE_MANAGE_PERMISSIONS)
        {
            @Override
            protected Long resolveCompanyId(Long businessId)
            {
                CrmServiceTicket ticket = ticketMapper.selectById(businessId);
                return ticket == null ? null : ticket.getCompanyId();
            }
        };
    }

    private abstract static class CrmFileBusinessHandler implements FileBusinessHandler
    {
        private final FileProperties fileProperties;
        private final String businessType;
        private final String[] viewPermissions;
        private final String[] managePermissions;

        private CrmFileBusinessHandler(FileProperties fileProperties, String businessType)
        {
            this(fileProperties, businessType, VIEW_PERMISSIONS, MANAGE_PERMISSIONS);
        }

        private CrmFileBusinessHandler(FileProperties fileProperties, String businessType,
                String[] viewPermissions, String[] managePermissions)
        {
            this.fileProperties = fileProperties;
            this.businessType = businessType;
            this.viewPermissions = viewPermissions;
            this.managePermissions = managePermissions;
        }

        protected abstract Long resolveCompanyId(Long businessId);

        @Override
        public String getBusinessType()
        {
            return businessType;
        }

        @Override
        public boolean exists(Long companyId, Long businessId)
        {
            if (companyId == null || businessId == null)
            {
                return false;
            }
            Long ownerCompanyId = resolveCompanyId(businessId);
            return ownerCompanyId != null && companyId.equals(ownerCompanyId);
        }

        @Override
        public boolean belongsToCompany(Long companyId, Long businessId)
        {
            if (companyId == null || businessId == null)
            {
                return false;
            }
            if (!companyId.equals(fileProperties.getCompanyId()))
            {
                return false;
            }
            return companyId.equals(resolveCompanyId(businessId));
        }

        @Override
        public boolean canManageAttachment(Long userId, Long companyId, Long businessId)
        {
            return belongsToCompany(companyId, businessId) && hasAnyPermission(userId, managePermissions);
        }

        @Override
        public boolean canViewAttachment(Long userId, Long companyId, Long businessId)
        {
            return belongsToCompany(companyId, businessId) && hasAnyPermission(userId, viewPermissions);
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
