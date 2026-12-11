package com.bory.sales.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.customer.contract.support.ContractQuotaValidator;
import com.bory.customer.contract.domain.vo.ContractLineOption;
import com.bory.customer.contract.mapper.CustomerContractLineMapper;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.mapper.CustomerAddressMapper;
import com.bory.customer.mapper.CustomerContactMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.ReserveCommand;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.service.IInventoryReservationService;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.domain.SalesOrderLine;
import com.bory.sales.domain.SalesReservationView;
import com.bory.sales.mapper.SalesOrderLineMapper;
import com.bory.sales.mapper.SalesOrderMapper;
import com.bory.sales.domain.vo.SalesOrderImportResult;
import com.bory.sales.domain.vo.SalesOrderImportResult.RowError;
import com.bory.sales.domain.vo.SalesOrderImportVO;
import com.bory.sales.service.ISalesOrderService;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 销售订单服务实现
 * <p>
 * 创建订单只落单据快照与价税，不动库存；审核时按库存余额 FIFO 建立预占
 * （委托 IInventoryReservationService），作废时释放有效预占。
 * 发货进度（delivered_qty）的唯一写入口在 ISalesDeliveryService.postDelivery。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class SalesOrderServiceImpl implements ISalesOrderService
{
    /** 编码业务类型：销售订单（与 sys_number_rule.business_type 一致，不是 rule_code） */
    private static final String BUSINESS_TYPE_SO = "SALES_ORDER";

    private static final String ORDER_DRAFT = "DRAFT";

    private static final String ORDER_APPROVED = "APPROVED";

    private static final String ORDER_PARTIAL_DELIVERED = "PARTIAL_DELIVERED";

    private static final String ORDER_CANCELLED = "CANCELLED";

    private static final String RES_UNRESERVED = "UNRESERVED";

    private static final String RES_PARTIAL = "PARTIAL";

    private static final String RES_RESERVED = "RESERVED";

    private static final String RES_RELEASED = "RELEASED";

    private static final String LINE_OPEN = "OPEN";

    private static final String LINE_CANCELLED = "CANCELLED";

    private static final String RESV_ACTIVE = "ACTIVE";

    private static final String RESV_PARTIAL = "PARTIAL";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    private static final String MATERIAL_NORMAL = "0";

    private static final String SITE_ENABLED = "ENABLED";

    private static final String CUSTOMER_NORMAL = "0";

    private static final String SOURCE_DOC_TYPE = "SALES_ORDER";

    private static final String ADDRESS_TYPE_SHIPPING = "1";

    private static final String FLAG_YES = "1";

    private static final BigDecimal ZERO6 = BigDecimal.ZERO.setScale(6);

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /** 导入：无有效合约明细时的策略配置键 */
    private static final String IMPORT_MODE_CONFIG_KEY = "sales.import.contract.mode";

    private static final String IMPORT_MODE_STRICT = "STRICT";

    private static final String IMPORT_MODE_WARN = "WARN";

    private static final String IMPORT_MODE_OFF = "OFF";

    /** 合约明细：禁止导入销售订单 */
    private static final String IMPORT_FORBIDDEN_YES = "1";

    @Autowired
    private SalesOrderMapper orderMapper;

    @Autowired
    private SalesOrderLineMapper lineMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private CustomerAddressMapper addressMapper;

    @Autowired
    private CustomerContactMapper contactMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private InventoryReservationMapper reservationMapper;

    @Autowired
    private IInventoryReservationService reservationService;

    /** 统一业务编码引擎（替代旧编码中心 IBusinessCodeService） */
    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private ContractQuotaValidator contractQuotaValidator;

    @Autowired
    private CustomerContractLineMapper contractLineMapper;

    @Autowired
    private ISysConfigService sysConfigService;

    @Override
    public IPage<SalesOrder> selectOrderPage(Page<SalesOrder> page, SalesOrder query)
    {
        SalesOrder q = query == null ? new SalesOrder() : query;
        LambdaQueryWrapper<SalesOrder> wrapper = new LambdaQueryWrapper<SalesOrder>()
                .like(StringUtils.hasText(q.getOrderNo()), SalesOrder::getOrderNo, q.getOrderNo())
                .like(StringUtils.hasText(q.getCustomerName()), SalesOrder::getCustomerName, q.getCustomerName())
                .eq(StringUtils.hasText(q.getOrderStatus()), SalesOrder::getOrderStatus, q.getOrderStatus())
                .eq(StringUtils.hasText(q.getReserveStatus()), SalesOrder::getReserveStatus, q.getReserveStatus())
                .eq(q.getCustomerId() != null, SalesOrder::getCustomerId, q.getCustomerId())
                .eq(q.getWarehouseSiteId() != null, SalesOrder::getWarehouseSiteId, q.getWarehouseSiteId())
                .orderByDesc(SalesOrder::getOrderDate)
                .orderByDesc(SalesOrder::getId);
        return orderMapper.selectPage(page, wrapper);
    }

    @Override
    public SalesOrder selectOrderById(Long id)
    {
        SalesOrder order = orderMapper.selectById(id);
        if (order == null)
        {
            throw new ServiceException("销售订单不存在或已删除");
        }
        List<SalesOrderLine> lines = selectLines(id);
        for (SalesOrderLine line : lines)
        {
            line.setUnshippedQty(unshippedOf(line));
        }
        order.setLines(lines);
        return order;
    }

    @Override
    public Map<String, Object> selectCustomerDefaults(Long customerId)
    {
        Customer customer = requireCustomer(customerId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("customerId", String.valueOf(customer.getId()));
        data.put("customerCode", customer.getCustomerCode());
        data.put("customerName", customer.getCustomerName());
        data.put("currency", StringUtils.hasText(customer.getCurrency()) ? customer.getCurrency() : "CNY");
        data.put("taxRate", customer.getTaxRate() == null ? BigDecimal.ZERO : customer.getTaxRate());
        data.put("paymentTerm", customer.getPaymentTerm());
        data.put("creditLimit", customer.getCreditLimit() == null ? BigDecimal.ZERO : customer.getCreditLimit());

        String warehouseId = null;
        String warehouseName = null;
        if (customer.getDefaultWarehouseSiteId() != null)
        {
            Site site = siteMapper.selectById(customer.getDefaultWarehouseSiteId());
            if (site != null && SITE_ENABLED.equals(site.getStatus()))
            {
                warehouseId = String.valueOf(site.getId());
                warehouseName = site.getSiteName();
            }
        }
        data.put("defaultWarehouseSiteId", warehouseId);
        data.put("defaultWarehouseName", warehouseName);

        CustomerAddress address = defaultShippingAddress(customerId);
        data.put("addressId", address == null ? null : String.valueOf(address.getId()));
        data.put("receiverName", address == null ? null : address.getReceiverName());
        data.put("receiverPhone", address == null ? null : address.getReceiverMobile());
        data.put("shippingAddress", address == null ? null : fullAddress(address));

        CustomerContact contact = defaultContact(customerId);
        data.put("contactId", contact == null ? null : String.valueOf(contact.getId()));
        data.put("contactName", contact == null ? null : contact.getContactName());
        data.put("contactPhone", contact == null ? null : contact.getMobile());
        return data;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOrder(SalesOrder order, String operator)
    {
        if (order == null)
        {
            throw new ServiceException("销售订单不能为空");
        }
        Customer customer = requireCustomer(order.getCustomerId());
        Site warehouse = requireSite(order.getWarehouseSiteId(), "发货仓库");

        order.setCustomerCode(customer.getCustomerCode());
        order.setCustomerName(customer.getCustomerName());
        order.setWarehouseName(warehouse.getSiteName());
        if (!StringUtils.hasText(order.getOrderType()))
        {
            order.setOrderType("STANDARD");
        }
        if (!StringUtils.hasText(order.getCurrency()))
        {
            order.setCurrency(StringUtils.hasText(customer.getCurrency()) ? customer.getCurrency() : "CNY");
        }
        if (!StringUtils.hasText(order.getPaymentTerm()))
        {
            order.setPaymentTerm(customer.getPaymentTerm());
        }
        if (order.getTaxRate() == null)
        {
            order.setTaxRate(customer.getTaxRate() == null ? BigDecimal.ZERO : customer.getTaxRate());
        }
        if (order.getOrderDate() == null)
        {
            order.setOrderDate(LocalDate.now());
        }
        if (order.getDeliveryDate() == null)
        {
            order.setDeliveryDate(order.getOrderDate().plusDays(7));
        }
        fillContactAndAddress(order, customer.getId());

        List<SalesOrderLine> lines = order.getLines();
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("销售订单明细不能为空");
        }
        List<Long> materialIds = lines.stream().map(SalesOrderLine::getMaterialId).filter(Objects::nonNull).toList();
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(materialIds);
        List<Long> unitIds = materials.values().stream().map(Material::getBaseUnitId).filter(Objects::nonNull)
                .distinct().toList();
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(unitIds);

        BigDecimal totalQty = ZERO6;
        BigDecimal totalExcl = BigDecimal.ZERO.setScale(2);
        BigDecimal totalTax = BigDecimal.ZERO.setScale(2);
        BigDecimal totalIncl = BigDecimal.ZERO.setScale(2);
        int lineNo = 10;
        // 合约引用分组：同一订单多行引用同一合约行时按合计数量做额度校验
        Map<Long, List<SalesOrderLine>> contractGroups = new LinkedHashMap<>();
        for (SalesOrderLine line : lines)
        {
            if (line == null)
            {
                throw new ServiceException("销售订单明细行不能为空");
            }
            Material material = line.getMaterialId() == null ? null : materials.get(line.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除", lineNo / 10));
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】已停用或淘汰，不允许销售",
                        lineNo / 10, material.getMaterialCode()));
            }
            if (line.getOrderQty() == null || line.getOrderQty().signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行订购数量必须大于 0", lineNo / 10));
            }
            BigDecimal qty = line.getOrderQty().setScale(6, RoundingMode.HALF_UP);
            BigDecimal price = nvl(line.getUnitPriceExclTax()).setScale(6, RoundingMode.HALF_UP);
            if (price.signum() < 0)
            {
                throw new ServiceException(String.format("第 %d 行不含税单价不能为负数", lineNo / 10));
            }
            BigDecimal rate = line.getTaxRate() != null ? line.getTaxRate() : order.getTaxRate();
            rate = nvl(rate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal inclUnit = price.multiply(BigDecimal.ONE.add(rate.divide(HUNDRED, 6, RoundingMode.HALF_UP)))
                    .setScale(6, RoundingMode.HALF_UP);
            BigDecimal excl = price.multiply(qty).setScale(2, RoundingMode.HALF_UP);
            BigDecimal incl = inclUnit.multiply(qty).setScale(2, RoundingMode.HALF_UP);

            line.setLineNo(lineNo);
            line.setMaterialCode(material.getMaterialCode());
            line.setMaterialName(material.getMaterialName());
            line.setSpecModel(material.getSpecModel());
            line.setBaseUnitId(material.getBaseUnitId());
            line.setBaseUom(material.getBaseUnitId() == null ? null : unitNames.get(material.getBaseUnitId()));
            line.setOrderQty(qty);
            line.setReservedQty(ZERO6);
            line.setDeliveredQty(ZERO6);
            line.setUnitPriceExclTax(price);
            line.setTaxRate(rate);
            line.setUnitPriceInclTax(inclUnit);
            line.setAmountExclTax(excl);
            line.setAmountInclTax(incl);
            line.setTaxAmount(incl.subtract(excl));
            if (line.getLineDeliveryDate() == null)
            {
                line.setLineDeliveryDate(order.getDeliveryDate());
            }
            line.setLineStatus(LINE_OPEN);

            if (line.getContractLineId() != null)
            {
                contractGroups.computeIfAbsent(line.getContractLineId(), key -> new ArrayList<>()).add(line);
            }

            totalQty = totalQty.add(qty);
            totalExcl = totalExcl.add(excl);
            totalIncl = totalIncl.add(incl);
            totalTax = totalTax.add(incl.subtract(excl));
            lineNo += 10;
        }

        applyContractQuota(order, customer, contractGroups);

        BigDecimal creditLimit = customer.getCreditLimit();
        if (creditLimit != null && creditLimit.signum() > 0 && totalIncl.compareTo(creditLimit) > 0)
        {
            throw new ServiceException(String.format("客户【%s】信用额度不足：额度 %s，本次价税合计 %s",
                    customer.getCustomerName(), creditLimit.stripTrailingZeros().toPlainString(),
                    totalIncl.stripTrailingZeros().toPlainString()));
        }

        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查单据；
        // MyBatis-Plus 的 ASSIGN_ID 对已赋值的 id 不再生成，落库仍是同一雪花值
        order.setId(IdWorker.getId());
        // 取号：与本次保存同事务（REQUIRED），订单插入失败时流水一并回滚；紧贴 insert 缩短行锁持有
        order.setOrderNo(businessNumberService.generate(BUSINESS_TYPE_SO, buildNumberContext(order), order.getId()));
        order.setOrderStatus(ORDER_DRAFT);
        order.setReserveStatus(RES_UNRESERVED);
        order.setTotalQty(totalQty);
        order.setTotalAmountExclTax(totalExcl);
        order.setTotalTaxAmount(totalTax);
        order.setTotalAmountInclTax(totalIncl);
        order.setApprovedBy(null);
        order.setApprovedTime(null);
        order.setCreateBy(operator);
        order.setUpdateBy(operator);
        orderMapper.insert(order);

        for (SalesOrderLine line : lines)
        {
            line.setId(null);
            line.setOrderId(order.getId());
            line.setCreateBy(operator);
            line.setUpdateBy(operator);
            lineMapper.insert(line);
        }
        return order.getId();
    }

    /**
     * 组装编码上下文：只放「字段目录内 + 规则真正会用到」的字段。
     * <p>
     * 键名必须与 NumberFieldCatalog / NumberFieldProvider 注册的 field 一致。
     * 当前 SALES_ORDER V1 规则 = SO + yyyyMM + 5 位流水，不依赖业务字段；
     * 启用条件规则（如按订单类型分流）后在此补值，例如：
     * {@code context.put("sourceType", order.getOrderType());}
     * </p>
     */
    private Map<String, Object> buildNumberContext(SalesOrder order)
    {
        Map<String, Object> context = new HashMap<>(4);
        return context;
    }

    /**
     * Excel 导入销售订单：整单原子，先把全部行校验完再落库。
     * <p>
     * 一份文件只导入一张订单：订单头取首行，后续行留空视为继承首行，填了不同值按该行报错。
     * 明细按「客户 + 物料料号」匹配有效合约行：命中且 import_forbidden=1 硬拦截；
     * 未命中时按 sales.import.contract.mode 处理（STRICT 拦截 / WARN 提示放行 / OFF 不校验）。
     * 合约额度预检只读不锁行，最终额度仍由 createOrder 加锁判定。
     * </p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesOrderImportResult importOrder(List<SalesOrderImportVO> rows, String operator)
    {
        if (rows == null || rows.isEmpty())
        {
            throw new ServiceException("导入数据为空，请填写 Excel 后重试");
        }
        SalesOrderImportVO head = rows.get(0);
        if (head == null)
        {
            throw new ServiceException("Excel 表头与导入模板不一致，请下载最新模板后重新填写");
        }
        List<RowError> errors = new ArrayList<>();
        List<RowError> warnings = new ArrayList<>();
        int headRowNo = 2;
        for (int i = 1; i < rows.size(); i++)
        {
            SalesOrderImportVO row = rows.get(i);
            if (row == null)
            {
                continue;
            }
            int rowNo = i + 2;
            checkHeaderConflict(head.getCustomerCode(), row.getCustomerCode(), rowNo, "客户编码", errors);
            checkHeaderConflict(head.getCustomerName(), row.getCustomerName(), rowNo, "客户名称", errors);
            checkHeaderConflict(head.getWarehouseCode(), row.getWarehouseCode(), rowNo, "发货仓库编码", errors);
            checkHeaderConflict(head.getOrderDate(), row.getOrderDate(), rowNo, "订单日期", errors);
            checkHeaderConflict(head.getDeliveryDate(), row.getDeliveryDate(), rowNo, "要求交期", errors);
            checkHeaderConflict(head.getCurrency(), row.getCurrency(), rowNo, "币种", errors);
            checkHeaderConflict(head.getPaymentTerm(), row.getPaymentTerm(), rowNo, "付款条件", errors);
            checkHeaderConflict(head.getSalesperson(), row.getSalesperson(), rowNo, "销售员", errors);
            checkHeaderConflict(head.getReceiverName(), row.getReceiverName(), rowNo, "收货人", errors);
            checkHeaderConflict(head.getReceiverPhone(), row.getReceiverPhone(), rowNo, "收货电话", errors);
            checkHeaderConflict(head.getShippingAddress(), row.getShippingAddress(), rowNo, "收货地址", errors);
            if (row.getTaxRate() != null && head.getTaxRate() != null
                    && row.getTaxRate().compareTo(head.getTaxRate()) != 0)
            {
                errors.add(new RowError(rowNo, null,
                        "税率与首行不一致（首行：" + head.getTaxRate() + "）"));
            }
        }

        String customerCode = trimToNull(head.getCustomerCode());
        Customer customer = null;
        if (customerCode == null)
        {
            errors.add(new RowError(headRowNo, null, "客户编码不能为空"));
        }
        else
        {
            List<Customer> customers = customerMapper.selectList(
                    new LambdaQueryWrapper<Customer>().eq(Customer::getCustomerCode, customerCode));
            if (customers == null || customers.isEmpty())
            {
                errors.add(new RowError(headRowNo, null, "客户编码【" + customerCode + "】不存在"));
            }
            else
            {
                customer = customers.get(0);
            }
        }

        String warehouseCode = trimToNull(head.getWarehouseCode());
        Site warehouse = null;
        if (warehouseCode == null)
        {
            errors.add(new RowError(headRowNo, null, "发货仓库编码不能为空"));
        }
        else
        {
            List<Site> sites = siteMapper.selectList(
                    new LambdaQueryWrapper<Site>().eq(Site::getSiteCode, warehouseCode));
            if (sites == null || sites.isEmpty())
            {
                errors.add(new RowError(headRowNo, null, "发货仓库编码【" + warehouseCode + "】不存在"));
            }
            else if (!SITE_ENABLED.equals(sites.get(0).getStatus()))
            {
                errors.add(new RowError(headRowNo, null, "发货仓库【" + sites.get(0).getSiteName() + "】已停用"));
            }
            else
            {
                warehouse = sites.get(0);
            }
        }

        LocalDate orderDate = parseImportDate(head.getOrderDate(), "订单日期", headRowNo, errors);
        LocalDate deliveryDate = parseImportDate(head.getDeliveryDate(), "要求交期", headRowNo, errors);
        if (orderDate != null && deliveryDate != null && deliveryDate.isBefore(orderDate))
        {
            errors.add(new RowError(headRowNo, null, "要求交期不能早于订单日期"));
        }
        if (head.getTaxRate() != null
                && (head.getTaxRate().signum() < 0 || head.getTaxRate().compareTo(HUNDRED) > 0))
        {
            errors.add(new RowError(headRowNo, null, "税率应在 0~100 之间"));
        }

        Set<String> materialCodes = new HashSet<>();
        for (SalesOrderImportVO row : rows)
        {
            if (row == null)
            {
                continue;
            }
            String code = trimToNull(row.getMaterialCode());
            if (code != null)
            {
                materialCodes.add(code);
            }
        }
        Map<String, Material> materialByCode = new HashMap<>();
        if (!materialCodes.isEmpty())
        {
            List<Material> materials = materialMapper.selectList(
                    new LambdaQueryWrapper<Material>().in(Material::getMaterialCode, materialCodes));
            for (Material material : materials)
            {
                materialByCode.put(material.getMaterialCode().toUpperCase(Locale.ROOT), material);
            }
        }

        String mode = resolveImportMode();
        Map<Long, List<ContractLineOption>> optionsByMaterial = new HashMap<>();
        if (customer != null && !IMPORT_MODE_OFF.equals(mode))
        {
            List<ContractLineOption> options = contractLineMapper.selectActiveLineOptions(customer.getId(), null);
            for (ContractLineOption option : options)
            {
                BigDecimal occupied = nvl(contractLineMapper.sumOrderedQtyReadOnly(option.getId()));
                BigDecimal available = nvl(option.getContractQty()).subtract(occupied);
                if (available.signum() <= 0)
                {
                    continue;
                }
                option.setOccupiedQty(occupied);
                option.setAvailableQty(available);
                option.setUnitPriceExclTax(exclUnitPrice(option));
                optionsByMaterial.computeIfAbsent(option.getMaterialId(), key -> new ArrayList<>()).add(option);
            }
        }

        Map<Long, BigDecimal> usedByContractLine = new HashMap<>();
        List<SalesOrderLine> lines = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++)
        {
            SalesOrderImportVO row = rows.get(i);
            if (row == null)
            {
                continue;
            }
            int rowNo = i + 2;
            String code = trimToNull(row.getMaterialCode());
            if (code == null)
            {
                errors.add(new RowError(rowNo, null, "物料料号不能为空"));
                continue;
            }
            Material material = materialByCode.get(code.toUpperCase(Locale.ROOT));
            if (material == null)
            {
                errors.add(new RowError(rowNo, code, "物料料号不存在或已删除"));
                continue;
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                errors.add(new RowError(rowNo, code, "物料已停用或淘汰，不允许销售"));
                continue;
            }
            if (row.getOrderQty() == null || row.getOrderQty().signum() <= 0)
            {
                errors.add(new RowError(rowNo, code, "数量必须大于 0"));
                continue;
            }
            BigDecimal qty = row.getOrderQty().setScale(6, RoundingMode.HALF_UP);
            BigDecimal price = row.getUnitPriceExclTax();
            if (price != null && price.signum() < 0)
            {
                errors.add(new RowError(rowNo, code, "不含税单价不能为负数"));
                continue;
            }

            ContractLineOption matched = null;
            boolean contractCheck = customer != null && !IMPORT_MODE_OFF.equals(mode);
            if (contractCheck)
            {
                List<ContractLineOption> candidates = optionsByMaterial.get(material.getId());
                boolean forbidden = false;
                if (candidates != null)
                {
                    for (ContractLineOption option : candidates)
                    {
                        if (IMPORT_FORBIDDEN_YES.equals(option.getImportForbidden()))
                        {
                            forbidden = true;
                            continue;
                        }
                        BigDecimal available = nvl(option.getAvailableQty())
                                .subtract(nvl(usedByContractLine.get(option.getId())));
                        if (available.compareTo(qty) >= 0)
                        {
                            matched = option;
                            break;
                        }
                    }
                    if (matched == null)
                    {
                        errors.add(new RowError(rowNo, code, forbidden
                                ? "该物料在有效合约中已禁止导入，不能下单"
                                : "有效合约剩余额度不足"));
                        continue;
                    }
                }
                else if (IMPORT_MODE_STRICT.equals(mode))
                {
                    errors.add(new RowError(rowNo, code, "未找到该客户的有效合约明细"));
                    continue;
                }
                else
                {
                    warnings.add(new RowError(rowNo, code, "未找到有效合约明细，已按 WARN 策略放行"));
                }
            }

            BigDecimal linePrice;
            BigDecimal lineTaxRate;
            if (matched != null)
            {
                BigDecimal expected = nvl(matched.getUnitPriceExclTax());
                if (price != null && price.setScale(6, RoundingMode.HALF_UP).compareTo(expected) != 0)
                {
                    errors.add(new RowError(rowNo, code, String.format("不含税单价 %s 与合约价 %s 不一致",
                            price.setScale(6, RoundingMode.HALF_UP).toPlainString(), expected.toPlainString())));
                    continue;
                }
                linePrice = expected;
                lineTaxRate = matched.getTaxRate();
                usedByContractLine.merge(matched.getId(), qty, BigDecimal::add);
            }
            else
            {
                if (price == null)
                {
                    errors.add(new RowError(rowNo, code, "未引用合约时不含税单价不能为空"));
                    continue;
                }
                linePrice = price.setScale(6, RoundingMode.HALF_UP);
                lineTaxRate = head.getTaxRate();
            }

            LocalDate lineDeliveryDate = parseImportDate(row.getLineDeliveryDate(), "行交期", rowNo, errors);
            SalesOrderLine line = new SalesOrderLine();
            line.setMaterialId(material.getId());
            line.setContractLineId(matched == null ? null : matched.getId());
            line.setOrderQty(qty);
            line.setUnitPriceExclTax(linePrice);
            line.setTaxRate(lineTaxRate);
            line.setLineDeliveryDate(lineDeliveryDate);
            line.setRemark(trimToNull(row.getRemark()));
            lines.add(line);
        }

        if (!errors.isEmpty())
        {
            return SalesOrderImportResult.failed(errors);
        }
        SalesOrder order = new SalesOrder();
        order.setCustomerId(customer.getId());
        order.setWarehouseSiteId(warehouse.getId());
        order.setOrderDate(orderDate);
        order.setDeliveryDate(deliveryDate);
        order.setCurrency(trimToNull(head.getCurrency()));
        order.setPaymentTerm(trimToNull(head.getPaymentTerm()));
        order.setSalesperson(trimToNull(head.getSalesperson()));
        order.setTaxRate(head.getTaxRate());
        order.setRemark(trimToNull(head.getRemark()));
        String receiverName = trimToNull(head.getReceiverName());
        if (receiverName != null)
        {
            order.setReceiverName(receiverName);
            order.setReceiverPhone(trimToNull(head.getReceiverPhone()));
            order.setShippingAddress(trimToNull(head.getShippingAddress()));
        }
        order.setLines(lines);
        Long orderId = createOrder(order, operator);
        return SalesOrderImportResult.ok(orderId, order.getOrderNo(), lines.size(), warnings);
    }

    /**
     * 未税单价：含税价按合约税率还原，口径与 ContractQuotaValidator#assertPriceMatches 一致（6 位小数）。
     */
    private BigDecimal exclUnitPrice(ContractLineOption option)
    {
        BigDecimal price = nvl(option.getContractPrice());
        if (FLAG_YES.equals(option.getIsTaxIncluded()))
        {
            BigDecimal divisor = BigDecimal.ONE.add(nvl(option.getTaxRate()).divide(HUNDRED, 6, RoundingMode.HALF_UP));
            return price.divide(divisor, 6, RoundingMode.HALF_UP);
        }
        return price.setScale(6, RoundingMode.HALF_UP);
    }

    /**
     * 无有效合约明细时的导入策略：配置缺失或非法时按 STRICT 处理。
     */
    private String resolveImportMode()
    {
        String value = sysConfigService.selectConfigByKey(IMPORT_MODE_CONFIG_KEY);
        if (!StringUtils.hasText(value))
        {
            return IMPORT_MODE_STRICT;
        }
        String mode = value.trim().toUpperCase(Locale.ROOT);
        if (IMPORT_MODE_STRICT.equals(mode) || IMPORT_MODE_WARN.equals(mode) || IMPORT_MODE_OFF.equals(mode))
        {
            return mode;
        }
        return IMPORT_MODE_STRICT;
    }

    /**
     * 表头字段一致性：后续行留空视为继承首行，填了不同值按该行报错。
     */
    private void checkHeaderConflict(String firstValue, String currentValue, int rowNo, String field,
                                     List<RowError> errors)
    {
        String current = trimToNull(currentValue);
        if (current == null)
        {
            return;
        }
        String first = trimToNull(firstValue);
        if (!current.equals(first))
        {
            errors.add(new RowError(rowNo, null, field + "与首行不一致（首行：" + (first == null ? "空" : first) + "）"));
        }
    }

    /**
     * 解析导入日期，兼容 yyyy-MM-dd / yyyy/MM/dd / yyyy.MM.dd；空值返回 null，格式错误记入 errors。
     */
    private LocalDate parseImportDate(String text, String field, int rowNo, List<RowError> errors)
    {
        String value = trimToNull(text);
        if (value == null)
        {
            return null;
        }
        String normalized = value.replace('/', '-').replace('.', '-');
        try
        {
            return LocalDate.parse(normalized);
        }
        catch (DateTimeParseException e)
        {
            errors.add(new RowError(rowNo, null, field + "格式不正确（" + value + "），应为 yyyy-MM-dd"));
            return null;
        }
    }

    private static String trimToNull(String value)
    {
        if (value == null)
        {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 合约行硬控：明细行引用合约时，锁行校验剩余额度、物料与单价一致性，并回填订单头合约快照。
     * <p>
     * 合约单价是唯一价格基准：引用合约行的明细必须按合约价执行（含税价自动还原未税）。
     * 草稿订单即占用额度；作废/软删订单由额度聚合 SQL 天然排除，无需回写。
     * </p>
     */
    private void applyContractQuota(SalesOrder order, Customer customer, Map<Long, List<SalesOrderLine>> groups)
    {
        if (groups.isEmpty())
        {
            return;
        }
        Set<Long> contractIds = new HashSet<>();
        for (Map.Entry<Long, List<SalesOrderLine>> entry : groups.entrySet())
        {
            List<SalesOrderLine> group = entry.getValue();
            BigDecimal groupQty = ZERO6;
            for (SalesOrderLine line : group)
            {
                groupQty = groupQty.add(nvl(line.getOrderQty()));
            }
            SalesOrderLine first = group.get(0);
            ContractQuotaValidator.QuotaCheck check = contractQuotaValidator.lockAndCheck(
                    entry.getKey(), customer.getId(), first.getMaterialId(), groupQty);
            for (SalesOrderLine line : group)
            {
                int rowNo = line.getLineNo() == null ? 0 : line.getLineNo() / 10;
                contractQuotaValidator.assertMaterialMatches(check, line.getMaterialId(), rowNo);
                contractQuotaValidator.assertPriceMatches(check, line.getUnitPriceExclTax(), rowNo);
            }
            contractIds.add(check.contract().getId());
            if (order.getContractId() != null && !Objects.equals(order.getContractId(), check.contract().getId()))
            {
                throw new ServiceException("订单关联合约与明细引用的合约不一致，请刷新后重试");
            }
            if (order.getContractId() == null)
            {
                order.setContractId(check.contract().getId());
                order.setContractNo(check.contract().getSystemCode());
            }
        }
        // 混合单：明细引用多个不同合约时，订单头不落单一合约
        if (contractIds.size() > 1)
        {
            order.setContractId(null);
            order.setContractNo(null);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveOrder(Long id, String operator)
    {
        SalesOrder order = lockOrder(id);
        if (ORDER_CANCELLED.equals(order.getOrderStatus()))
        {
            throw new ServiceException("订单已作废，不能审核");
        }
        if (!ORDER_DRAFT.equals(order.getOrderStatus()))
        {
            throw new ServiceException("仅草稿状态允许审核，请刷新后重试");
        }
        List<SalesOrderLine> lines = selectLines(id);
        if (lines.isEmpty())
        {
            throw new ServiceException("订单没有明细行，不能审核");
        }

        BigDecimal totalOrderQty = ZERO6;
        BigDecimal totalReservedQty = ZERO6;
        // 余额预载一次：同一次审批的所有明细行共享同一快照（查询条件与排序和逐行版一致），
        // 避免大订单按行 N+1 查余额表；reserve 成功后同步扣减快照可用量，
        // 保证同物料多行时后一行看到的可用量与逐行紧查询口径相同
        Set<Long> atpMaterialIds = new HashSet<>();
        for (SalesOrderLine line : lines)
        {
            if (nvl(line.getOrderQty()).subtract(nvl(line.getReservedQty())).signum() > 0
                    && line.getMaterialId() != null)
            {
                atpMaterialIds.add(line.getMaterialId());
            }
        }
        Map<Long, List<InventoryBalance>> balancesByMaterial = new HashMap<>();
        if (!atpMaterialIds.isEmpty())
        {
            List<InventoryBalance> atpBalances = balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                    .eq(InventoryBalance::getWarehouseSiteId, order.getWarehouseSiteId())
                    .in(InventoryBalance::getMaterialId, atpMaterialIds)
                    .eq(InventoryBalance::getStockStatus, STOCK_AVAILABLE)
                    .gt(InventoryBalance::getAvailableQty, BigDecimal.ZERO)
                    .orderByAsc(InventoryBalance::getGmtCreate)
                    .orderByAsc(InventoryBalance::getId));
            for (InventoryBalance balance : atpBalances)
            {
                balancesByMaterial.computeIfAbsent(balance.getMaterialId(), key -> new ArrayList<>()).add(balance);
            }
        }
        for (SalesOrderLine line : lines)
        {
            BigDecimal orderQty = nvl(line.getOrderQty());
            BigDecimal remaining = orderQty.subtract(nvl(line.getReservedQty()));
            totalOrderQty = totalOrderQty.add(orderQty);
            BigDecimal newReserved = nvl(line.getReservedQty());
            if (remaining.signum() > 0)
            {
                List<InventoryBalance> balances = balancesByMaterial.getOrDefault(line.getMaterialId(), List.of());
                for (InventoryBalance balance : balances)
                {
                    if (remaining.signum() <= 0)
                    {
                        break;
                    }
                    BigDecimal alloc = nvl(balance.getAvailableQty()).min(remaining)
                            .setScale(6, RoundingMode.HALF_UP);
                    if (alloc.signum() <= 0)
                    {
                        continue;
                    }
                    ReserveCommand command = new ReserveCommand();
                    command.setSourceDocType(SOURCE_DOC_TYPE);
                    command.setSourceDocId(order.getId());
                    command.setSourceDocNo(order.getOrderNo());
                    command.setSourceLineId(line.getId());
                    command.setBalanceId(balance.getId());
                    command.setReservedQty(alloc);
                    command.setRemark("销售订单审核锁库");
                    reservationService.reserve(command, operator);
                    // 快照扣减：同物料后续行复用预载结果时看到的是本次预占后的可用量
                    balance.setAvailableQty(nvl(balance.getAvailableQty()).subtract(alloc));
                    newReserved = newReserved.add(alloc);
                    remaining = remaining.subtract(alloc);
                }
                SalesOrderLine update = new SalesOrderLine();
                update.setId(line.getId());
                update.setReservedQty(newReserved);
                update.setUpdateBy(operator);
                lineMapper.updateById(update);
            }
            totalReservedQty = totalReservedQty.add(newReserved);
        }

        SalesOrder update = new SalesOrder();
        update.setId(order.getId());
        update.setOrderStatus(ORDER_APPROVED);
        update.setReserveStatus(reserveStatusOf(totalOrderQty, totalReservedQty));
        update.setApprovedBy(operator);
        update.setApprovedTime(LocalDateTime.now());
        update.setUpdateBy(operator);
        orderMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long id, String operator)
    {
        SalesOrder order = lockOrder(id);
        if (ORDER_CANCELLED.equals(order.getOrderStatus()))
        {
            return;
        }
        if (!ORDER_DRAFT.equals(order.getOrderStatus()) && !ORDER_APPROVED.equals(order.getOrderStatus()))
        {
            throw new ServiceException("已发货订单不能作废，请先处理发货单");
        }
        List<SalesOrderLine> lines = selectLines(id);
        for (SalesOrderLine line : lines)
        {
            if (nvl(line.getDeliveredQty()).signum() > 0)
            {
                throw new ServiceException(String.format("第 %d 行已发生发货，不能作废订单",
                        line.getLineNo() == null ? 0 : line.getLineNo() / 10));
            }
        }

        List<InventoryReservation> reservations = reservationMapper.selectList(
                new LambdaQueryWrapper<InventoryReservation>()
                        .eq(InventoryReservation::getSourceDocType, SOURCE_DOC_TYPE)
                        .eq(InventoryReservation::getSourceDocId, id)
                        .in(InventoryReservation::getStatus, RESV_ACTIVE, RESV_PARTIAL));
        for (InventoryReservation reservation : reservations)
        {
            BigDecimal remaining = nvl(reservation.getReservedQty()).subtract(nvl(reservation.getFulfilledQty()));
            if (remaining.signum() > 0)
            {
                reservationService.release(reservation.getId(), operator);
            }
        }

        for (SalesOrderLine line : lines)
        {
            SalesOrderLine update = new SalesOrderLine();
            update.setId(line.getId());
            update.setLineStatus(LINE_CANCELLED);
            update.setUpdateBy(operator);
            lineMapper.updateById(update);
        }

        SalesOrder update = new SalesOrder();
        update.setId(id);
        update.setOrderStatus(ORDER_CANCELLED);
        update.setReserveStatus(RES_RELEASED);
        update.setUpdateBy(operator);
        orderMapper.updateById(update);
    }

    @Override
    public List<SalesOrderLine> selectUnshippedLines(Long orderId)
    {
        SalesOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("销售订单不存在或已删除");
        }
        Map<Long, List<InventoryReservation>> reservationMap = reservationsByLine(orderId);
        Map<Long, Site> sites = reservationSites(reservationMap.values().stream().flatMap(List::stream).toList());
        List<SalesOrderLine> result = new ArrayList<>();
        for (SalesOrderLine line : selectLines(orderId))
        {
            if (LINE_CANCELLED.equals(line.getLineStatus()))
            {
                continue;
            }
            BigDecimal unshipped = unshippedOf(line);
            if (unshipped.signum() <= 0)
            {
                continue;
            }
            line.setUnshippedQty(unshipped);
            List<SalesReservationView> views = new ArrayList<>();
            for (InventoryReservation reservation : reservationMap.getOrDefault(line.getId(), List.of()))
            {
                BigDecimal remaining = nvl(reservation.getReservedQty())
                        .subtract(nvl(reservation.getFulfilledQty()));
                if (remaining.signum() > 0)
                {
                    views.add(toReservationView(reservation, remaining, sites));
                }
            }
            line.setReservations(views);
            result.add(line);
        }
        return result;
    }

    @Override
    public List<SalesOrder> selectDispatchableOrders()
    {
        return orderMapper.selectList(new LambdaQueryWrapper<SalesOrder>()
                .in(SalesOrder::getOrderStatus, ORDER_APPROVED, ORDER_PARTIAL_DELIVERED)
                .orderByDesc(SalesOrder::getOrderDate)
                .orderByDesc(SalesOrder::getId)
                .last("LIMIT 200"));
    }

    /** 按订单行归集有效预占（ACTIVE/PARTIAL） */
    private Map<Long, List<InventoryReservation>> reservationsByLine(Long orderId)
    {
        List<InventoryReservation> reservations = reservationMapper.selectList(
                new LambdaQueryWrapper<InventoryReservation>()
                        .eq(InventoryReservation::getSourceDocType, SOURCE_DOC_TYPE)
                        .eq(InventoryReservation::getSourceDocId, orderId)
                        .in(InventoryReservation::getStatus, RESV_ACTIVE, RESV_PARTIAL)
                        .orderByAsc(InventoryReservation::getId));
        Map<Long, List<InventoryReservation>> grouped = new HashMap<>();
        for (InventoryReservation reservation : reservations)
        {
            grouped.computeIfAbsent(reservation.getSourceLineId(), key -> new ArrayList<>()).add(reservation);
        }
        return grouped;
    }

    /** 预占关联的库区/库位名称一次性批量装载 */
    private Map<Long, Site> reservationSites(List<InventoryReservation> reservations)
    {
        Set<Long> siteIds = new HashSet<>();
        for (InventoryReservation reservation : reservations)
        {
            if (reservation.getZoneSiteId() != null)
            {
                siteIds.add(reservation.getZoneSiteId());
            }
            if (reservation.getLocationSiteId() != null)
            {
                siteIds.add(reservation.getLocationSiteId());
            }
        }
        Map<Long, Site> sites = new HashMap<>();
        if (siteIds.isEmpty())
        {
            return sites;
        }
        for (Site site : siteMapper.selectBatchIds(siteIds))
        {
            sites.put(site.getId(), site);
        }
        return sites;
    }

    private SalesReservationView toReservationView(InventoryReservation reservation, BigDecimal remaining,
            Map<Long, Site> sites)
    {
        SalesReservationView view = new SalesReservationView();
        view.setId(reservation.getId());
        view.setReservationNo(reservation.getReservationNo());
        view.setBalanceId(reservation.getBalanceId());
        view.setZoneSiteId(reservation.getZoneSiteId());
        view.setLocationSiteId(reservation.getLocationSiteId());
        view.setLotNo(reservation.getLotNo());
        view.setStockStatus(reservation.getStockStatus());
        view.setReservedQty(reservation.getReservedQty());
        view.setFulfilledQty(reservation.getFulfilledQty());
        view.setRemainingQty(remaining);
        Site zone = reservation.getZoneSiteId() == null ? null : sites.get(reservation.getZoneSiteId());
        Site location = reservation.getLocationSiteId() == null ? null : sites.get(reservation.getLocationSiteId());
        view.setZoneName(zone == null ? null : zone.getSiteName());
        view.setLocationCode(location == null ? null : location.getSiteCode());
        view.setLocationName(location == null ? null : location.getSiteName());
        return view;
    }

    private List<SalesOrderLine> selectLines(Long orderId)
    {
        return lineMapper.selectList(new LambdaQueryWrapper<SalesOrderLine>()
                .eq(SalesOrderLine::getOrderId, orderId)
                .orderByAsc(SalesOrderLine::getLineNo)
                .orderByAsc(SalesOrderLine::getId));
    }

    private SalesOrder lockOrder(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("销售订单ID不能为空");
        }
        SalesOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null)
        {
            throw new ServiceException("销售订单不存在或已删除");
        }
        return order;
    }

    private Customer requireCustomer(Long customerId)
    {
        if (customerId == null)
        {
            throw new ServiceException("请选择客户");
        }
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        if (!CUSTOMER_NORMAL.equals(customer.getStatus()))
        {
            throw new ServiceException(String.format("客户【%s】当前状态不允许下单（仅正常状态可销售）",
                    customer.getCustomerName()));
        }
        return customer;
    }

    private Site requireSite(Long siteId, String label)
    {
        if (siteId == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        Site site = siteMapper.selectById(siteId);
        if (site == null)
        {
            throw new ServiceException(label + "不存在或已删除");
        }
        if (!SITE_ENABLED.equals(site.getStatus()))
        {
            throw new ServiceException(label + "【" + site.getSiteName() + "】已停用");
        }
        return site;
    }

    /**
     * 收货人/地址/联系人缺省时，从客户默认收货地址与默认联系人补齐快照。
     */
    private void fillContactAndAddress(SalesOrder order, Long customerId)
    {
        if (!StringUtils.hasText(order.getReceiverName()))
        {
            CustomerAddress address = defaultShippingAddress(customerId);
            if (address != null)
            {
                order.setShippingAddressId(address.getId());
                order.setReceiverName(address.getReceiverName());
                order.setReceiverPhone(address.getReceiverMobile());
                order.setShippingAddress(fullAddress(address));
            }
        }
        if (!StringUtils.hasText(order.getContactName()))
        {
            CustomerContact contact = defaultContact(customerId);
            if (contact != null)
            {
                order.setContactId(contact.getId());
                order.setContactName(contact.getContactName());
                order.setContactPhone(contact.getMobile());
            }
        }
    }

    private CustomerAddress defaultShippingAddress(Long customerId)
    {
        List<CustomerAddress> list = addressMapper.selectList(new LambdaQueryWrapper<CustomerAddress>()
                .eq(CustomerAddress::getCustomerId, customerId)
                .eq(CustomerAddress::getAddressType, ADDRESS_TYPE_SHIPPING)
                .eq(CustomerAddress::getIsDefault, FLAG_YES)
                .orderByDesc(CustomerAddress::getId));
        return list.isEmpty() ? null : list.get(0);
    }

    private CustomerContact defaultContact(Long customerId)
    {
        List<CustomerContact> list = contactMapper.selectList(new LambdaQueryWrapper<CustomerContact>()
                .eq(CustomerContact::getCustomerId, customerId)
                .eq(CustomerContact::getIsDefault, FLAG_YES)
                .orderByDesc(CustomerContact::getId));
        return list.isEmpty() ? null : list.get(0);
    }

    private String fullAddress(CustomerAddress address)
    {
        StringBuilder builder = new StringBuilder();
        append(builder, address.getProvince());
        append(builder, address.getCity());
        append(builder, address.getDistrict());
        append(builder, address.getDetailAddress());
        return builder.toString();
    }

    private void append(StringBuilder builder, String part)
    {
        if (StringUtils.hasText(part))
        {
            builder.append(part);
        }
    }

    private String reserveStatusOf(BigDecimal totalOrderQty, BigDecimal totalReservedQty)
    {
        if (totalReservedQty.signum() <= 0)
        {
            return RES_UNRESERVED;
        }
        return totalReservedQty.compareTo(totalOrderQty) >= 0 ? RES_RESERVED : RES_PARTIAL;
    }

    private BigDecimal unshippedOf(SalesOrderLine line)
    {
        return nvl(line.getOrderQty()).subtract(nvl(line.getDeliveredQty())).max(ZERO6);
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO6 : value;
    }
}
