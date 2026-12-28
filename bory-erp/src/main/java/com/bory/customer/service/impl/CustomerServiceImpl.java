package com.bory.customer.service.impl;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.core.domain.entity.User;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.domain.CustomerBank;
import com.bory.customer.domain.CustomerChangeLog;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.domain.CustomerExternalRef;
import com.bory.customer.domain.CustomerOwner;
import com.bory.customer.domain.CustomerTag;
import com.bory.customer.domain.CustomerTagRel;
import com.bory.customer.mapper.CustomerAddressMapper;
import com.bory.customer.mapper.CustomerBankMapper;
import com.bory.customer.mapper.CustomerContactMapper;
import com.bory.customer.mapper.CustomerExternalRefMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.mapper.CustomerOwnerMapper;
import com.bory.customer.mapper.CustomerTagRelMapper;
import com.bory.customer.service.ICustomerBankService;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.service.ICustomerOwnerService;
import com.bory.customer.service.ICustomerService;
import com.bory.customer.service.ICustomerTagService;
import com.bory.customer.support.CustomerBatchGuard;
import com.bory.customer.support.CustomerDataScopeSupport;
import com.bory.customer.support.CustomerMaskUtils;
import com.bory.system.mapper.UserMapper;
import com.bory.system.service.IBusinessCodeService;

/**
 * 客户主档Service业务层处理
 * <p>
 * 单表 CRUD 全走 MyBatis-Plus BaseMapper。客户编码由编码中心按 CUSTOMER 规则发号
 * （取号即占号，保存失败也不回退，见 IBusinessCodeService 约定），前端传入的编码一律忽略；
 * 创建人/更新人取当前登录账号，审计时间由 BaseEntity 的 fill 声明交给 MetaObjectHandler。
 * 归属销售员为空即回到公海池，移交同时写 customer_owner 履历；所有写操作记审计日志；
 * 删除是逻辑删除，并在同一事务内逻辑清理子档（联系人/地址/银行/负责人）与标签关系。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class CustomerServiceImpl extends ServiceImpl<CustomerMapper, Customer> implements ICustomerService
{
    /** 客户编码规则标识（sys_code_rule.rule_code） */
    private static final String RULE_CUSTOMER = "CUSTOMER";

    /** 归属状态：公海池 */
    private static final String POOL_PUBLIC = "0";

    /** 归属状态：私海跟进中 */
    private static final String POOL_PRIVATE = "1";

    /** 归属状态：已成交 */
    private static final String POOL_DEAL = "2";

    /** 客户状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 客户状态：冻结 */
    private static final String STATUS_FROZEN = "1";

    /** 客户状态：流失 */
    private static final String STATUS_LOST = "2";

    /** 新增默认值：客户类型 1（终端制造） */
    private static final String DEFAULT_CUSTOMER_TYPE = "1";

    /** 新增默认值：客户分级 B（重点） */
    private static final String DEFAULT_CUSTOMER_LEVEL = "B";

    /** 新增默认值：交易币种 */
    private static final String DEFAULT_CURRENCY = "CNY";

    /** 新增默认值：付款条件（月结30天） */
    private static final String DEFAULT_PAYMENT_TERM = "NET30";

    /** 新增默认值：默认税率(%) */
    private static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("13.00");

    /** 允许的付款条件：与字典 erp_customer_payment_term 对齐 */
    private static final Set<String> PAYMENT_TERMS = Set.of("COD", "NET30", "NET60", "NET90");

    /** 归属销售员选择器上限 */
    private static final int OWNER_OPTION_LIMIT = 500;

    /** 模糊查询长度上限：与实体 @Size / 数据库列宽保持一致，避免超长模式串进入 SQL */
    private static final int CUSTOMER_CODE_QUERY_MAX_LENGTH = 64;

    private static final int CUSTOMER_NAME_QUERY_MAX_LENGTH = 128;

    private static final int SHORT_NAME_QUERY_MAX_LENGTH = 64;

    private static final int CREDIT_CODE_QUERY_MAX_LENGTH = 64;

    private static final int INDUSTRY_QUERY_MAX_LENGTH = 64;

    private static final String MODULE_MASTER = "MASTER";

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private CustomerContactMapper contactMapper;

    @Autowired
    private CustomerAddressMapper addressMapper;

    @Autowired
    private CustomerBankMapper bankMapper;

    @Autowired
    private CustomerOwnerMapper ownerMapper;

    @Autowired
    private CustomerTagRelMapper tagRelMapper;

    @Autowired
    private CustomerExternalRefMapper externalRefMapper;

    @Autowired
    private UserMapper sysUserMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ICustomerBankService bankService;

    @Autowired
    private ICustomerOwnerService ownerService;

    @Autowired
    private ICustomerTagService tagService;

    @Autowired
    private ICustomerChangeLogService changeLogService;

    @Override
    public Customer selectCustomerById(Long id)
    {
        return customerMapper.selectById(id);
    }

    @Override
    public Customer selectCustomerDetailById(Long id, boolean unmask)
    {
        Customer customer = customerMapper.selectById(id);
        if (customer == null)
        {
            return null;
        }
        CustomerDataScopeSupport.assertAccessible(customer);
        List<CustomerContact> contacts = contactMapper.selectList(new LambdaQueryWrapper<CustomerContact>()
                .eq(CustomerContact::getCustomerId, id)
                .orderByDesc(CustomerContact::getIsDefault)
                .orderByAsc(CustomerContact::getGmtCreate));
        List<CustomerAddress> addresses = addressMapper.selectList(new LambdaQueryWrapper<CustomerAddress>()
                .eq(CustomerAddress::getCustomerId, id)
                .orderByDesc(CustomerAddress::getIsDefault)
                .orderByAsc(CustomerAddress::getGmtCreate));
        if (!unmask)
        {
            contacts.forEach(CustomerMaskUtils::maskContact);
            addresses.forEach(CustomerMaskUtils::maskAddress);
        }
        customer.setContacts(contacts);
        customer.setAddresses(addresses);
        customer.setBanks(bankService.selectBankListByCustomerId(id));
        customer.setOwners(ownerService.selectOwnerHistory(id));
        customer.setTags(tagService.selectTagsByCustomerId(id));
        customer.setExternalRefs(externalRefMapper.selectList(new LambdaQueryWrapper<CustomerExternalRef>()
                .eq(CustomerExternalRef::getCustomerId, id)
                .orderByAsc(CustomerExternalRef::getId)));
        fillOwnerNames(Collections.singletonList(customer));
        return customer;
    }

    @Override
    public List<Customer> selectCustomerList(Customer customer)
    {
        List<Customer> list = customerMapper.selectList(customerWrapper(customer));
        enrichList(list);
        return list;
    }

    @Override
    public IPage<Customer> selectCustomerPage(Page<Customer> page, Customer customer)
    {
        IPage<Customer> result = customerMapper.selectCustomerPage(page, customerWrapper(customer));
        enrichList(result.getRecords());
        return result;
    }

    @Override
    public List<Customer> selectCustomerOptions(Customer customer)
    {
        Customer query = customer == null ? new Customer() : customer;
        String customerCode = StringUtils.trimToNull(query.getCustomerCode());
        String customerName = StringUtils.trimToNull(query.getCustomerName());
        String shortName = StringUtils.trimToNull(query.getShortName());
        validateQueryLength(customerCode, CUSTOMER_CODE_QUERY_MAX_LENGTH, "客户编码");
        validateQueryLength(customerName, CUSTOMER_NAME_QUERY_MAX_LENGTH, "客户全称");
        validateQueryLength(shortName, SHORT_NAME_QUERY_MAX_LENGTH, "客户简称");
        String customerCodePattern = customerCode == null ? null : escapeLike(customerCode) + "%";
        String customerNamePattern = customerName == null ? null : "%" + escapeLike(customerName) + "%";
        String shortNamePattern = shortName == null ? null : "%" + escapeLike(shortName) + "%";
        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<Customer>()
                .select(Customer::getId, Customer::getCustomerCode, Customer::getCustomerName,
                        Customer::getShortName, Customer::getCurrency, Customer::getPaymentTerm)
                .apply(customerCodePattern != null, "customer_code LIKE {0} ESCAPE '\\\\'", customerCodePattern)
                .apply(customerNamePattern != null, "customer_name LIKE {0} ESCAPE '\\\\'", customerNamePattern)
                .apply(shortNamePattern != null, "short_name LIKE {0} ESCAPE '\\\\'", shortNamePattern)
                .eq(Customer::getStatus, STATUS_NORMAL)
                .orderByAsc(Customer::getCustomerCode)
                .last("LIMIT 200");
        CustomerDataScopeSupport.applyScope(wrapper);
        return customerMapper.selectList(wrapper);
    }

    @Override
    public List<OwnerOption> selectOwnerOptions()
    {
        List<User> users = sysUserMapper.selectList(new LambdaQueryWrapper<User>()
                .select(User::getUserId, User::getUserName, User::getCnName)
                .eq(User::getStatus, "0")
                .orderByAsc(User::getUserId)
                .last("LIMIT " + OWNER_OPTION_LIMIT));
        return users.stream()
                .map(user -> new OwnerOption(user.getUserId(), user.getUserName(), user.getCnName()))
                .toList();
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private LambdaQueryWrapper<Customer> customerWrapper(Customer customer)
    {
        Customer query = customer == null ? new Customer() : customer;
        String customerCode = StringUtils.trimToNull(query.getCustomerCode());
        String customerName = StringUtils.trimToNull(query.getCustomerName());
        String shortName = StringUtils.trimToNull(query.getShortName());
        String creditCode = StringUtils.trimToNull(query.getCreditCode());
        String industry = StringUtils.trimToNull(query.getIndustry());
        validateQueryLength(customerCode, CUSTOMER_CODE_QUERY_MAX_LENGTH, "客户编码");
        validateQueryLength(customerName, CUSTOMER_NAME_QUERY_MAX_LENGTH, "客户全称");
        validateQueryLength(shortName, SHORT_NAME_QUERY_MAX_LENGTH, "客户简称");
        validateQueryLength(creditCode, CREDIT_CODE_QUERY_MAX_LENGTH, "统一社会信用代码");
        validateQueryLength(industry, INDUSTRY_QUERY_MAX_LENGTH, "所属行业");
        String customerCodePattern = customerCode == null ? null : escapeLike(customerCode) + "%";
        String customerNamePattern = customerName == null ? null : "%" + escapeLike(customerName) + "%";
        String shortNamePattern = shortName == null ? null : "%" + escapeLike(shortName) + "%";
        String creditCodePattern = creditCode == null ? null : escapeLike(creditCode) + "%";
        String industryPattern = industry == null ? null : "%" + escapeLike(industry) + "%";
        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<Customer>()
                .apply(customerCodePattern != null, "customer_code LIKE {0} ESCAPE '\\\\'", customerCodePattern)
                .apply(customerNamePattern != null, "customer_name LIKE {0} ESCAPE '\\\\'", customerNamePattern)
                .apply(shortNamePattern != null, "short_name LIKE {0} ESCAPE '\\\\'", shortNamePattern)
                .apply(creditCodePattern != null, "credit_code LIKE {0} ESCAPE '\\\\'", creditCodePattern)
                .apply(industryPattern != null, "industry LIKE {0} ESCAPE '\\\\'", industryPattern)
                .eq(StringUtils.isNotEmpty(query.getCustomerType()), Customer::getCustomerType, query.getCustomerType())
                .eq(StringUtils.isNotEmpty(query.getCustomerLevel()), Customer::getCustomerLevel, query.getCustomerLevel())
                .eq(StringUtils.isNotEmpty(query.getPoolStatus()), Customer::getPoolStatus, query.getPoolStatus())
                .eq(StringUtils.isNotEmpty(query.getStatus()), Customer::getStatus, query.getStatus())
                .eq(query.getOwnerUserId() != null, Customer::getOwnerUserId, query.getOwnerUserId());
        CustomerDataScopeSupport.applyScope(wrapper);
        return wrapper;
    }

    /** 查询条件长度校验：超长直接拒绝，避免大模式串进入 SQL */
    private void validateQueryLength(String value, int maxLength, String label)
    {
        if (value != null && value.length() > maxLength)
        {
            throw new ServiceException(label + "查询条件过长，长度不能超过" + maxLength + "个字符");
        }
    }

    /** LIKE 通配符转义：剔首尾空格并转义通配符，避免 % _ 被当通配符匹配 */
    private String escapeLike(String keyword)
    {
        if (keyword == null)
        {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty())
        {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertCustomer(Customer customer)
    {
        customer.setId(null);
        customer.setDelFlag(null);
        // 编码只能由编码中心发号，前端传入的值不作数
        customer.setCustomerCode(null);
        normalizeBaseFields(customer);
        applyCreateDefaults(customer);
        customer.setCustomerCode(businessCodeService.generate(RULE_CUSTOMER));
        fillAudit(customer, true);
        int rows;
        try
        {
            rows = customerMapper.insert(customer);
        }
        catch (DuplicateKeyException e)
        {
            // 唯一索引兜底并发：uk_customer_code
            throw new ServiceException("客户编码已存在，请刷新后重试");
        }
        changeLogService.record(customer, MODULE_MASTER, "CREATE", null, snapshot(customer), customer.getChangeReason());
        if (customer.getOwnerUserId() != null)
        {
            ownerService.assignOwner(customer.getId(), customer.getOwnerUserId(), customer.getPoolStatus(), "新建客户默认归属");
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateCustomer(Customer customer)
    {
        if (customer.getId() == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        Customer existing = customerMapper.selectById(customer.getId());
        if (existing == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        CustomerDataScopeSupport.assertAccessible(existing);
        // 部分字段更新：显式提交空全称视为非法，未提交（null）则保持原值
        if (customer.getCustomerName() != null && StringUtils.isBlank(customer.getCustomerName()))
        {
            throw new ServiceException("客户全称不能为空");
        }
        // 空串 = 显式清空：必须在 normalizeBaseFields 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(customer.getRemark());
        normalizeBaseFields(customer);
        validateRules(customer);
        // 归属/归属状态只能走分配接口（写负责人履历、校验启用账号并落审计），编辑接口不得旁路
        boolean ownerChanged = customer.getOwnerUserId() != null
                && !Objects.equals(customer.getOwnerUserId(), existing.getOwnerUserId());
        boolean poolChanged = customer.getPoolStatus() != null
                && !Objects.equals(customer.getPoolStatus(), existing.getPoolStatus());
        if (ownerChanged || poolChanged)
        {
            throw new ServiceException("客户归属及归属状态请通过分配功能调整");
        }
        customer.setOwnerUserId(null);
        customer.setPoolStatus(null);
        // 编码永久唯一且不可变更；创建审计字段不允许被回写
        customer.setCustomerCode(null);
        customer.setDelFlag(null);
        fillAudit(customer, false);
        Map<String, Object> before = snapshot(existing);
        int rows = customerMapper.updateById(customer);
        if (clearRemark)
        {
            // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）；
            // 必须补在下面 selectById 之前，否则变更日志的 after 快照看不到这次置空
            customerMapper.update(null, Wrappers.<Customer>lambdaUpdate()
                    .set(Customer::getRemark, null)
                    .eq(Customer::getId, customer.getId()));
        }
        Customer after = customerMapper.selectById(customer.getId());
        changeLogService.record(customer.getId(), existing.getCustomerCode(), MODULE_MASTER, "UPDATE",
                before, snapshot(after), customer.getChangeReason());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int transferOwner(Customer customer)
    {
        if (customer.getId() == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        return ownerService.assignOwner(customer.getId(), customer.getOwnerUserId(),
                customer.getPoolStatus(), customer.getChangeReason());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteCustomerByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        CustomerBatchGuard.assertWithinLimit(ids);
        List<Long> idList = List.of(ids);
        List<Customer> customers = customerMapper.selectByIds(idList);
        for (Customer customer : customers)
        {
            CustomerDataScopeSupport.assertAccessible(customer);
        }
        for (Customer customer : customers)
        {
            changeLogService.record(customer, MODULE_MASTER, "DELETE", snapshot(customer), null, null);
        }
        // 子档统一逻辑删除（del_flag 2），标签关系为物理删除
        tagRelMapper.delete(new LambdaQueryWrapper<CustomerTagRel>()
                .in(CustomerTagRel::getCustomerId, idList));
        contactMapper.delete(new LambdaQueryWrapper<CustomerContact>()
                .in(CustomerContact::getCustomerId, idList));
        addressMapper.delete(new LambdaQueryWrapper<CustomerAddress>()
                .in(CustomerAddress::getCustomerId, idList));
        bankMapper.delete(new LambdaQueryWrapper<CustomerBank>()
                .in(CustomerBank::getCustomerId, idList));
        ownerMapper.delete(new LambdaQueryWrapper<CustomerOwner>()
                .in(CustomerOwner::getCustomerId, idList));
        return customerMapper.deleteByIds(idList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int changeStatus(Customer customer)
    {
        if (customer.getId() == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        if (!isValidStatus(customer.getStatus()))
        {
            throw new ServiceException("客户状态只能是0（正常）、1（冻结）或2（流失）");
        }
        Customer existing = customerMapper.selectById(customer.getId());
        if (existing == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        CustomerDataScopeSupport.assertAccessible(existing);
        Customer update = new Customer();
        update.setId(customer.getId());
        update.setStatus(customer.getStatus());
        fillAudit(update, false);
        int rows = customerMapper.updateById(update);
        changeLogService.record(existing, MODULE_MASTER, "STATUS", snapshot(existing),
                snapshot(customerMapper.selectById(customer.getId())), customer.getChangeReason());
        return rows;
    }

    /** 列表页批量富化：负责人姓名 + 首要联系人（掩码）+ 标签 */
    private void enrichList(List<Customer> customers)
    {
        if (customers == null || customers.isEmpty())
        {
            return;
        }
        fillOwnerNames(customers);
        fillDefaultContacts(customers);
        tagService.fillTags(customers);
    }

    /** 首要联系人批量补全：列表只展示姓名与掩码手机号 */
    private void fillDefaultContacts(List<Customer> customers)
    {
        List<Long> customerIds = customers.stream().map(Customer::getId).filter(Objects::nonNull).toList();
        if (customerIds.isEmpty())
        {
            return;
        }
        List<CustomerContact> contacts = contactMapper.selectList(new LambdaQueryWrapper<CustomerContact>()
                .in(CustomerContact::getCustomerId, customerIds)
                .eq(CustomerContact::getIsDefault, "1"));
        Map<Long, CustomerContact> contactMap = contacts.stream()
                .collect(Collectors.toMap(CustomerContact::getCustomerId, Function.identity(), (a, b) -> a));
        for (Customer customer : customers)
        {
            CustomerContact contact = contactMap.get(customer.getId());
            if (contact != null)
            {
                customer.setDefaultContactName(contact.getContactName());
                customer.setDefaultContactMobile(CustomerMaskUtils.maskMobile(contact.getMobile()));
            }
        }
    }

    /** 去噪与空串归一：单值列留空统一落 null */
    private void normalizeBaseFields(Customer customer)
    {
        customer.setCustomerName(StringUtils.trimToNull(customer.getCustomerName()));
        customer.setShortName(StringUtils.trimToNull(customer.getShortName()));
        customer.setCustomerType(StringUtils.trimToNull(customer.getCustomerType()));
        customer.setCustomerLevel(StringUtils.trimToNull(customer.getCustomerLevel()));
        customer.setIndustry(StringUtils.trimToNull(customer.getIndustry()));
        customer.setCreditCode(StringUtils.trimToNull(customer.getCreditCode()));
        customer.setInvoiceTitle(StringUtils.trimToNull(customer.getInvoiceTitle()));
        customer.setRemark(StringUtils.trimToNull(customer.getRemark()));
        customer.setChangeReason(StringUtils.trimToNull(customer.getChangeReason()));
        customer.setPaymentTerm(StringUtils.trimToNull(customer.getPaymentTerm()));
        if (StringUtils.isNotEmpty(customer.getPaymentTerm()))
        {
            customer.setPaymentTerm(customer.getPaymentTerm().toUpperCase());
        }
        if (StringUtils.isNotEmpty(customer.getCurrency()))
        {
            customer.setCurrency(customer.getCurrency().trim().toUpperCase());
        }
    }

    /** 新增时的列默认值：与库端 default 保持一致，前端清空字段时不至于写入空串 */
    private void applyCreateDefaults(Customer customer)
    {
        customer.setCustomerType(StringUtils.isEmpty(customer.getCustomerType())
                ? DEFAULT_CUSTOMER_TYPE : customer.getCustomerType());
        customer.setCustomerLevel(StringUtils.isEmpty(customer.getCustomerLevel())
                ? DEFAULT_CUSTOMER_LEVEL : customer.getCustomerLevel());
        customer.setCreditLimit(customer.getCreditLimit() == null
                ? BigDecimal.ZERO : customer.getCreditLimit());
        customer.setPaymentTerm(StringUtils.isEmpty(customer.getPaymentTerm())
                ? DEFAULT_PAYMENT_TERM : customer.getPaymentTerm());
        customer.setTaxRate(customer.getTaxRate() == null ? DEFAULT_TAX_RATE : customer.getTaxRate());
        customer.setCurrency(StringUtils.isEmpty(customer.getCurrency())
                ? DEFAULT_CURRENCY : customer.getCurrency());
        customer.setIsAlsoSupplier(StringUtils.isEmpty(customer.getIsAlsoSupplier()) ? "0" : customer.getIsAlsoSupplier());
        // 没有归属销售员的客户只能在公海池
        customer.setPoolStatus(customer.getOwnerUserId() == null ? POOL_PUBLIC
                : (StringUtils.isEmpty(customer.getPoolStatus()) ? POOL_PRIVATE : customer.getPoolStatus()));
        customer.setStatus(StringUtils.isEmpty(customer.getStatus()) ? STATUS_NORMAL : customer.getStatus());
        validateRules(customer);
    }

    /** 业务规则校验：状态/归属/付款条件/税率/客商同体 */
    private void validateRules(Customer customer)
    {
        if (customer.getStatus() != null && !isValidStatus(customer.getStatus()))
        {
            throw new ServiceException("客户状态只能是0（正常）、1（冻结）或2（流失）");
        }
        if (customer.getPoolStatus() != null && !isValidPoolStatus(customer.getPoolStatus()))
        {
            throw new ServiceException("归属状态只能是0（公海池）、1（私海跟进中）或2（已成交）");
        }
        if (customer.getOwnerUserId() != null && POOL_PUBLIC.equals(customer.getPoolStatus()))
        {
            throw new ServiceException("有归属销售员的客户归属状态不能为公海池");
        }
        if (StringUtils.isNotEmpty(customer.getPaymentTerm()) && !PAYMENT_TERMS.contains(customer.getPaymentTerm()))
        {
            throw new ServiceException("付款条件只能是 COD / NET30 / NET60 / NET90");
        }
        if (customer.getTaxRate() != null
                && (customer.getTaxRate().compareTo(BigDecimal.ZERO) < 0
                || customer.getTaxRate().compareTo(new BigDecimal("100")) > 0))
        {
            throw new ServiceException("默认税率必须在 0 到 100 之间");
        }
        if (customer.getIsAlsoSupplier() != null && !"0".equals(customer.getIsAlsoSupplier())
                && !"1".equals(customer.getIsAlsoSupplier()))
        {
            throw new ServiceException("客商同体只能是0（否）或1（是）");
        }
    }

    /** 列表/详情的归属销售员姓名补全：按需要批量查 sys_user，避免逐行查询 */
    private void fillOwnerNames(List<Customer> customers)
    {
        if (customers == null || customers.isEmpty())
        {
            return;
        }
        Set<Long> ownerIds = customers.stream()
                .map(Customer::getOwnerUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ownerIds.isEmpty())
        {
            return;
        }
        Map<Long, User> userMap = sysUserMapper.selectByIds(ownerIds).stream()
                .collect(Collectors.toMap(User::getUserId, Function.identity(), (a, b) -> a));
        for (Customer customer : customers)
        {
            User user = userMap.get(customer.getOwnerUserId());
            if (user != null)
            {
                customer.setOwnerUserName(StringUtils.isNotEmpty(user.getCnName()) ? user.getCnName() : user.getUserName());
            }
        }
    }

    private boolean isValidStatus(String status)
    {
        return STATUS_NORMAL.equals(status) || STATUS_FROZEN.equals(status) || STATUS_LOST.equals(status);
    }

    private boolean isValidPoolStatus(String poolStatus)
    {
        return POOL_PUBLIC.equals(poolStatus) || POOL_PRIVATE.equals(poolStatus) || POOL_DEAL.equals(poolStatus);
    }

    private void fillAudit(Customer customer, boolean insert)
    {
        String operator = SecurityUtils.getUsername();
        customer.setUpdateBy(operator);
        if (insert)
        {
            customer.setCreateBy(operator);
        }
    }

    /** 主档日志快照：只记录业务列，不含子档与审计列 */
    private Map<String, Object> snapshot(Customer customer)
    {
        if (customer == null)
        {
            return null;
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("customerCode", customer.getCustomerCode());
        item.put("customerName", customer.getCustomerName());
        item.put("shortName", customer.getShortName());
        item.put("customerType", customer.getCustomerType());
        item.put("customerLevel", customer.getCustomerLevel());
        item.put("industry", customer.getIndustry());
        item.put("creditCode", customer.getCreditCode());
        item.put("invoiceTitle", customer.getInvoiceTitle());
        item.put("taxRate", customer.getTaxRate());
        item.put("creditLimit", customer.getCreditLimit());
        item.put("paymentTerm", customer.getPaymentTerm());
        item.put("currency", customer.getCurrency());
        item.put("defaultWarehouseSiteId", customer.getDefaultWarehouseSiteId());
        item.put("isAlsoSupplier", customer.getIsAlsoSupplier());
        item.put("linkedSupplierId", customer.getLinkedSupplierId());
        item.put("ownerUserId", customer.getOwnerUserId());
        item.put("poolStatus", customer.getPoolStatus());
        item.put("status", customer.getStatus());
        item.put("remark", customer.getRemark());
        return item;
    }
}
