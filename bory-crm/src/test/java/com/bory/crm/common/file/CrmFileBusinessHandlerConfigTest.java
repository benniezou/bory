package com.bory.crm.common.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.dms.config.FileProperties;
import com.bory.dms.handler.FileBusinessHandler;
import com.bory.common.utils.SecurityUtils;
import com.bory.crm.common.domain.CrmAuditEntity;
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

class CrmFileBusinessHandlerConfigTest
{
    @Test
    void registersThirteenUniqueBusinessTypesAndResolvesCompanyOwnership()
    {
        FileProperties properties = new FileProperties();
        properties.setCompanyId(1L);
        CrmFileBusinessHandlerConfig config = new CrmFileBusinessHandlerConfig();

        CrmCustomerMapper customerMapper = mock(CrmCustomerMapper.class);
        CrmFollowupPlanMapper planMapper = mock(CrmFollowupPlanMapper.class);
        CrmCustomerActivityMapper activityMapper = mock(CrmCustomerActivityMapper.class);
        CrmQuoteMapper quoteMapper = mock(CrmQuoteMapper.class);
        CrmQuoteVersionMapper versionMapper = mock(CrmQuoteVersionMapper.class);
        CrmContractMapper contractMapper = mock(CrmContractMapper.class);
        CrmContractChangeMapper changeMapper = mock(CrmContractChangeMapper.class);
        CrmReceivablePlanMapper receivablePlanMapper = mock(CrmReceivablePlanMapper.class);
        CrmReceivablePlanAdjustmentMapper adjustmentMapper = mock(CrmReceivablePlanAdjustmentMapper.class);
        CrmPaymentRecordMapper paymentMapper = mock(CrmPaymentRecordMapper.class);
        CrmCollectionFollowupMapper collectionMapper = mock(CrmCollectionFollowupMapper.class);
        CrmInvoiceApplicationMapper invoiceMapper = mock(CrmInvoiceApplicationMapper.class);
        CrmServiceTicketMapper ticketMapper = mock(CrmServiceTicketMapper.class);

        stub(customerMapper, new CrmCustomer());
        stub(planMapper, new CrmFollowupPlan());
        stub(activityMapper, new CrmCustomerActivity());
        stub(quoteMapper, new CrmQuote());
        stub(versionMapper, new CrmQuoteVersion());
        stub(contractMapper, new CrmContract());
        stub(changeMapper, new CrmContractChange());
        stub(receivablePlanMapper, new CrmReceivablePlan());
        stub(adjustmentMapper, new CrmReceivablePlanAdjustment());
        stub(paymentMapper, new CrmPaymentRecord());
        stub(collectionMapper, new CrmCollectionFollowup());
        stub(invoiceMapper, new CrmInvoiceApplication());
        stub(ticketMapper, new CrmServiceTicket());

        List<FileBusinessHandler> handlers = List.of(
                config.crmCustomerFileBusinessHandler(customerMapper, properties),
                config.crmFollowupPlanFileBusinessHandler(planMapper, properties),
                config.crmCustomerActivityFileBusinessHandler(activityMapper, properties),
                config.crmQuoteFileBusinessHandler(quoteMapper, properties),
                config.crmQuoteVersionFileBusinessHandler(versionMapper, properties),
                config.crmContractFileBusinessHandler(contractMapper, properties),
                config.crmContractChangeFileBusinessHandler(changeMapper, properties),
                config.crmReceivablePlanFileBusinessHandler(receivablePlanMapper, properties),
                config.crmReceivableAdjustmentFileBusinessHandler(adjustmentMapper, properties),
                config.crmPaymentFileBusinessHandler(paymentMapper, properties),
                config.crmCollectionFollowupFileBusinessHandler(collectionMapper, properties),
                config.crmInvoiceApplicationFileBusinessHandler(invoiceMapper, properties),
                config.crmServiceTicketFileBusinessHandler(ticketMapper, properties));

        Set<String> types = handlers.stream().map(FileBusinessHandler::getBusinessType)
                .collect(Collectors.toSet());
        assertEquals(13, handlers.size());
        assertEquals(13, types.size());
        assertTrue(types.containsAll(Set.of(
                "CRM_CUSTOMER", "CRM_FOLLOWUP_PLAN", "CRM_CUSTOMER_ACTIVITY",
                "CRM_QUOTE", "CRM_QUOTE_VERSION", "CRM_CONTRACT", "CRM_CONTRACT_CHANGE",
                "CRM_RECEIVABLE_PLAN", "CRM_RECEIVABLE_ADJUSTMENT", "CRM_PAYMENT",
                "CRM_COLLECTION_FOLLOWUP", "CRM_INVOICE_APPLICATION", "CRM_SERVICE_TICKET")));

        for (FileBusinessHandler handler : handlers)
        {
            assertTrue(handler.exists(1L, 100L), handler.getBusinessType());
            assertTrue(handler.belongsToCompany(1L, 100L), handler.getBusinessType());
            assertFalse(handler.belongsToCompany(2L, 100L), handler.getBusinessType());
            assertFalse(handler.exists(null, 100L), handler.getBusinessType());
        }
    }

    @Test
    void quoteAttachmentPermissionsFollowQuoteModuleCodes()
    {
        FileProperties properties = new FileProperties();
        properties.setCompanyId(1L);
        CrmQuoteMapper quoteMapper = mock(CrmQuoteMapper.class);
        stub(quoteMapper, new CrmQuote());
        FileBusinessHandler handler = new CrmFileBusinessHandlerConfig()
                .crmQuoteFileBusinessHandler(quoteMapper, properties);

        User listOnly = new User();
        listOnly.setUserId(9L);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class,
                org.mockito.Mockito.CALLS_REAL_METHODS))
        {
            security.when(() -> SecurityUtils.isAdmin(9L)).thenReturn(false);
            security.when(SecurityUtils::getLoginUser)
                    .thenReturn(new LoginUser(9L, 1L, listOnly, Set.of("crm:quote:list")));
            assertTrue(handler.canViewAttachment(9L, 1L, 100L));
            assertFalse(handler.canManageAttachment(9L, 1L, 100L));

            User submitter = new User();
            submitter.setUserId(10L);
            security.when(() -> SecurityUtils.isAdmin(10L)).thenReturn(false);
            security.when(SecurityUtils::getLoginUser)
                    .thenReturn(new LoginUser(10L, 1L, submitter, Set.of("crm:quote:submit")));
            assertTrue(handler.canManageAttachment(10L, 1L, 100L));
            assertFalse(handler.canViewAttachment(10L, 1L, 100L));
        }
    }

    @Test
    void contractAttachmentPermissionsSplitReadAndManage()
    {
        FileProperties properties = new FileProperties();
        properties.setCompanyId(1L);
        CrmContractMapper contractMapper = mock(CrmContractMapper.class);
        stub(contractMapper, new CrmContract());
        FileBusinessHandler handler = new CrmFileBusinessHandlerConfig()
                .crmContractFileBusinessHandler(contractMapper, properties);

        User listOnly = new User();
        listOnly.setUserId(11L);
        User adder = new User();
        adder.setUserId(12L);
        User editor = new User();
        editor.setUserId(13L);
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class,
                org.mockito.Mockito.CALLS_REAL_METHODS))
        {
            security.when(() -> SecurityUtils.isAdmin(11L)).thenReturn(false);
            security.when(SecurityUtils::getLoginUser)
                    .thenReturn(new LoginUser(11L, 1L, listOnly, Set.of("crm:contract:list")));
            assertTrue(handler.canViewAttachment(11L, 1L, 100L));
            assertFalse(handler.canManageAttachment(11L, 1L, 100L));

            security.when(() -> SecurityUtils.isAdmin(12L)).thenReturn(false);
            security.when(SecurityUtils::getLoginUser)
                    .thenReturn(new LoginUser(12L, 1L, adder, Set.of("crm:contract:add")));
            assertTrue(handler.canManageAttachment(12L, 1L, 100L));
            assertFalse(handler.canViewAttachment(12L, 1L, 100L));

            security.when(() -> SecurityUtils.isAdmin(13L)).thenReturn(false);
            security.when(SecurityUtils::getLoginUser)
                    .thenReturn(new LoginUser(13L, 1L, editor, Set.of("crm:contract:edit")));
            assertTrue(handler.canManageAttachment(13L, 1L, 100L));
            assertFalse(handler.canViewAttachment(13L, 1L, 100L));
        }
    }

    private static <T extends CrmAuditEntity> void stub(com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper,
            T entity)
    {
        entity.setCompanyId(1L);
        when(mapper.selectById(100L)).thenReturn(entity);
    }
}
