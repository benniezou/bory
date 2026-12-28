package com.bory.customer.contract.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.customer.contract.domain.CustomerContract;
import com.bory.customer.contract.domain.CustomerContractChange;
import com.bory.customer.contract.domain.CustomerContractLine;
import com.bory.customer.contract.domain.vo.ContractLineOption;
import com.bory.customer.contract.domain.vo.CustomerContractImportResult;
import com.bory.customer.contract.domain.vo.CustomerContractImportResult.RowError;
import com.bory.customer.contract.domain.vo.CustomerContractImportVO;
import com.bory.customer.contract.mapper.CustomerContractChangeMapper;
import com.bory.customer.contract.mapper.CustomerContractLineMapper;
import com.bory.customer.contract.mapper.CustomerContractMapper;
import com.bory.customer.contract.service.ICustomerContractService;
import com.bory.customer.contract.support.ContractQuotaValidator;
import com.bory.customer.domain.Customer;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

/**
 * 客户合约 Service 实现
 *
 * @author bory
 * @date 2026-12-01
 */
@Service
public class CustomerContractServiceImpl implements ICustomerContractService
{
    private static final String RULE_CODE = "CUSTOMER_CONTRACT";
    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_TERMINATED = "TERMINATED";
    private static final String MATERIAL_NORMAL = "0";
    private static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("13.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final String STATUS_EXPIRED = "EXPIRED";

    private static final String CHANGE_CREATE = "CREATE";
    private static final String CHANGE_UPDATE = "UPDATE";
    private static final String CHANGE_ACTIVATE = "ACTIVATE";
    private static final String CHANGE_TERMINATE = "TERMINATE";
    private static final String CHANGE_EXPIRE = "EXPIRE";
    private static final String CHANGE_DELETE = "DELETE";
    private static final String SYSTEM_OPERATOR = "SYSTEM";
    private static final int SUMMARY_MAX_LENGTH = 500;

    /** 模糊查询长度上限：与实体 @Size / 数据库列宽保持一致，避免超长模式串进入 SQL */
    private static final int SYSTEM_CODE_QUERY_MAX_LENGTH = 48;
    private static final int CONTRACT_NO_QUERY_MAX_LENGTH = 64;
    private static final int CUSTOMER_NAME_QUERY_MAX_LENGTH = 128;

    private static final Logger log = LoggerFactory.getLogger(CustomerContractServiceImpl.class);

    @Autowired
    private CustomerContractMapper contractMapper;

    @Autowired
    private CustomerContractLineMapper lineMapper;

    @Autowired
    private CustomerMapper customerMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private CustomerContractChangeMapper contractChangeMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public IPage<CustomerContract> selectContractPage(Page<CustomerContract> page, CustomerContract query)
    {
        expireOverdueContracts();
        String systemCode = query == null ? null : trimToNull(query.getSystemCode());
        String contractNo = query == null ? null : trimToNull(query.getContractNo());
        String customerName = query == null ? null : trimToNull(query.getCustomerName());
        validateQueryLength(systemCode, SYSTEM_CODE_QUERY_MAX_LENGTH, "合约流水号");
        validateQueryLength(contractNo, CONTRACT_NO_QUERY_MAX_LENGTH, "合同编号");
        validateQueryLength(customerName, CUSTOMER_NAME_QUERY_MAX_LENGTH, "客户名称");
        String systemCodePattern = systemCode == null ? null : escapeLike(systemCode) + "%";
        String contractNoPattern = contractNo == null ? null : escapeLike(contractNo) + "%";
        String customerNamePattern = customerName == null ? null : "%" + escapeLike(customerName) + "%";
        LambdaQueryWrapper<CustomerContract> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            // 编号类字段走前缀匹配可用索引；客户名称是快照列，保留包含匹配
            wrapper.apply(systemCodePattern != null, "system_code LIKE {0} ESCAPE '\\\\'", systemCodePattern)
                    .apply(contractNoPattern != null, "contract_no LIKE {0} ESCAPE '\\\\'", contractNoPattern)
                    .apply(customerNamePattern != null, "customer_name LIKE {0} ESCAPE '\\\\'", customerNamePattern)
                    .eq(query.getCustomerId() != null, CustomerContract::getCustomerId, query.getCustomerId())
                    .eq(StringUtils.hasText(query.getContractStatus()), CustomerContract::getContractStatus, query.getContractStatus());
        }
        wrapper.orderByDesc(CustomerContract::getGmtCreate);
        return contractMapper.selectPage(page, wrapper);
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
    public CustomerContract selectContractById(Long id)
    {
        CustomerContract contract = contractMapper.selectById(id);
        if (contract == null)
        {
            throw new ServiceException("合约不存在或已删除");
        }
        contract.setLines(selectLines(id, true));
        return contract;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createContract(CustomerContract contract, String operator)
    {
        if (contract == null)
        {
            throw new ServiceException("合约不能为空");
        }
        validateHeader(contract);
        Customer customer = requireCustomer(contract.getCustomerId());

        contract.setId(null);
        contract.setSystemCode(businessCodeService.generate(RULE_CODE));
        applyCustomerSnapshot(contract, customer);
        contract.setContractStatus(STATUS_DRAFT);
        contract.setCreateBy(operator);
        contract.setUpdateBy(operator);
        List<CustomerContractLine> lines = prepareLines(contract.getLines(), contract.getId());

        try
        {
            contractMapper.insert(contract);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该客户的合同编号已存在，请更换后重试");
        }
        for (CustomerContractLine line : lines)
        {
            line.setContractId(contract.getId());
            line.setCreateBy(operator);
            line.setUpdateBy(operator);
            lineMapper.insert(line);
        }
        recordChange(contract, CHANGE_CREATE, null, contract.getContractStatus(),
                null, snapshot(contract, lines),
                "新建合约草稿，明细 " + lines.size() + " 行", operator);
        return contract.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateContract(CustomerContract contract, String operator)
    {
        if (contract == null || contract.getId() == null)
        {
            throw new ServiceException("合约ID不能为空");
        }
        CustomerContract existing = contractMapper.selectById(contract.getId());
        if (existing == null)
        {
            throw new ServiceException("合约不存在或已删除");
        }
        if (!STATUS_DRAFT.equals(existing.getContractStatus()))
        {
            throw new ServiceException("仅草稿状态允许修改，已生效的合约请终止后重新签订");
        }
        // 变更留痕：在字段改写与明细重建前先拍快照
        CustomerContract beforeHeader = new CustomerContract();
        BeanUtils.copyProperties(existing, beforeHeader);
        List<CustomerContractLine> beforeLines = selectLines(existing.getId(), false);
        validateHeader(contract);
        Customer customer = requireCustomer(contract.getCustomerId());

        existing.setCustomerId(contract.getCustomerId());
        applyCustomerSnapshot(existing, customer);
        if (StringUtils.hasText(contract.getContractNo()))
        {
            existing.setContractNo(contract.getContractNo().trim());
        }
        else
        {
            existing.setContractNo(null);
        }
        existing.setSalespersonName(contract.getSalespersonName());
        existing.setSignDate(contract.getSignDate());
        existing.setValidFrom(contract.getValidFrom());
        existing.setValidTo(contract.getValidTo());
        existing.setCurrency(contract.getCurrency());
        existing.setPaymentTerm(contract.getPaymentTerm());
        existing.setDeliveryTerm(contract.getDeliveryTerm());
        existing.setTaxRate(contract.getTaxRate());
        existing.setRemark(contract.getRemark());
        existing.setUpdateBy(operator);

        List<CustomerContractLine> lines = prepareLines(contract.getLines(), existing.getId());
        try
        {
            contractMapper.updateById(existing);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该客户的合同编号已存在，请更换后重试");
        }
        // 草稿行整体重建：物理删除旧行，避免软删行占用 (contract_id, line_no) 唯一键
        lineMapper.deleteByContractIdPhysical(existing.getId());
        for (CustomerContractLine line : lines)
        {
            line.setContractId(existing.getId());
            line.setCreateBy(operator);
            line.setUpdateBy(operator);
            lineMapper.insert(line);
        }
        recordChange(existing, CHANGE_UPDATE, beforeHeader.getContractStatus(), existing.getContractStatus(),
                snapshot(beforeHeader, beforeLines), snapshot(existing, lines),
                describeHeaderDiff(beforeHeader, existing, beforeLines.size(), lines.size()), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteContract(Long id, String operator)
    {
        CustomerContract existing = contractMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("合约不存在或已删除");
        }
        if (!STATUS_DRAFT.equals(existing.getContractStatus()))
        {
            throw new ServiceException("仅草稿状态允许删除，已生效的合约请终止");
        }
        List<CustomerContractLine> lines = selectLines(id, false);
        lineMapper.deleteByContractIdPhysical(id);
        contractMapper.deleteById(id);
        recordChange(existing, CHANGE_DELETE, existing.getContractStatus(), null,
                snapshot(existing, lines), null,
                "删除草稿合约，明细 " + lines.size() + " 行", operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateContract(Long id, String operator)
    {
        CustomerContract existing = contractMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("合约不存在或已删除");
        }
        if (!STATUS_DRAFT.equals(existing.getContractStatus()))
        {
            throw new ServiceException("仅草稿状态允许激活");
        }
        if (existing.getValidTo() == null || existing.getValidTo().isBefore(LocalDate.now()))
        {
            throw new ServiceException("合约有效期已截止，请先修改有效期再激活");
        }
        Long lineCount = lineMapper.selectCount(
                new LambdaQueryWrapper<CustomerContractLine>().eq(CustomerContractLine::getContractId, id));
        if (lineCount == null || lineCount == 0)
        {
            throw new ServiceException("合约没有明细行，不能激活");
        }
        String beforeStatus = existing.getContractStatus();
        existing.setContractStatus(STATUS_ACTIVE);
        existing.setUpdateBy(operator);
        contractMapper.updateById(existing);
        recordChange(existing, CHANGE_ACTIVATE, beforeStatus, STATUS_ACTIVE,
                null, snapshot(existing, null),
                "合约状态 " + beforeStatus + " → " + STATUS_ACTIVE, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void terminateContract(Long id, String operator)
    {
        CustomerContract existing = contractMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("合约不存在或已删除");
        }
        String status = existing.getContractStatus();
        if (!STATUS_ACTIVE.equals(status) && !ContractQuotaValidator.STATUS_EXPIRED.equals(status))
        {
            throw new ServiceException("仅生效中或已到期的合约允许终止");
        }
        String beforeStatus = existing.getContractStatus();
        existing.setContractStatus(STATUS_TERMINATED);
        existing.setUpdateBy(operator);
        contractMapper.updateById(existing);
        recordChange(existing, CHANGE_TERMINATE, beforeStatus, STATUS_TERMINATED,
                null, snapshot(existing, null),
                "合约状态 " + beforeStatus + " → " + STATUS_TERMINATED, operator);
    }

    @Override
    public List<ContractLineOption> selectLineOptions(Long customerId, Long materialId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户ID不能为空");
        }
        expireOverdueContracts();
        List<ContractLineOption> options = lineMapper.selectActiveLineOptions(customerId, materialId);
        List<ContractLineOption> result = new ArrayList<>();
        for (ContractLineOption option : options)
        {
            BigDecimal occupied = nvl(lineMapper.sumOrderedQty(option.getId()));
            BigDecimal available = nvl(option.getContractQty()).subtract(occupied);
            if (available.signum() <= 0)
            {
                continue;
            }
            option.setOccupiedQty(occupied);
            option.setAvailableQty(available);
            option.setUnitPriceExclTax(exclUnitPrice(option));
            result.add(option);
        }
        return result;
    }

    /**
     * Excel 导入合约：整单原子，先把全部行校验完再落库。
     * <p>
     * 一份文件只导入一张合约：表头字段取首行，后续行留空视为继承首行，
     * 填写了不同值则按该行报错。物料只认料号，名称仅核对不参与匹配。
     * 任何错误都不写库，errors 按 Excel 行号返回，便于前端生成错误行报告。
     * </p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CustomerContractImportResult importContract(List<CustomerContractImportVO> rows, String operator)
    {
        if (rows == null || rows.isEmpty())
        {
            throw new ServiceException("导入数据为空，请填写 Excel 后重试");
        }
        CustomerContractImportVO head = rows.get(0);
        if (head == null)
        {
            throw new ServiceException("Excel 表头与导入模板不一致，请下载最新模板后重新填写");
        }
        List<RowError> errors = new ArrayList<>();
        int headRowNo = 2;
        for (int i = 1; i < rows.size(); i++)
        {
            CustomerContractImportVO row = rows.get(i);
            if (row == null)
            {
                continue;
            }
            int rowNo = i + 2;
            checkHeaderConflict(head.getCustomerCode(), row.getCustomerCode(), rowNo, "客户编码", errors);
            checkHeaderConflict(head.getCustomerName(), row.getCustomerName(), rowNo, "客户名称", errors);
            checkHeaderConflict(head.getContractNo(), row.getContractNo(), rowNo, "合同编号", errors);
            checkHeaderConflict(head.getSalespersonName(), row.getSalespersonName(), rowNo, "签约销售员", errors);
            checkHeaderConflict(head.getSignDate(), row.getSignDate(), rowNo, "签约日期", errors);
            checkHeaderConflict(head.getValidFrom(), row.getValidFrom(), rowNo, "生效开始", errors);
            checkHeaderConflict(head.getValidTo(), row.getValidTo(), rowNo, "生效截止", errors);
            checkHeaderConflict(head.getCurrency(), row.getCurrency(), rowNo, "结算币种", errors);
            checkHeaderConflict(head.getPaymentTerm(), row.getPaymentTerm(), rowNo, "付款条件", errors);
            checkHeaderConflict(head.getDeliveryTerm(), row.getDeliveryTerm(), rowNo, "交货条款", errors);
            checkHeaderConflict(head.getRemark(), row.getRemark(), rowNo, "备注", errors);
            if (row.getTaxRate() != null && head.getTaxRate() != null
                    && row.getTaxRate().compareTo(head.getTaxRate()) != 0)
            {
                errors.add(new RowError(rowNo, null,
                        "合同税率与首行不一致（首行：" + head.getTaxRate() + "）"));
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

        LocalDate signDate = parseImportDate(head.getSignDate(), "签约日期", headRowNo, errors);
        LocalDate validFrom = parseImportDate(head.getValidFrom(), "生效开始", headRowNo, errors);
        LocalDate validTo = parseImportDate(head.getValidTo(), "生效截止", headRowNo, errors);
        if (!StringUtils.hasText(head.getValidFrom()))
        {
            errors.add(new RowError(headRowNo, null, "生效开始不能为空"));
        }
        if (!StringUtils.hasText(head.getValidTo()))
        {
            errors.add(new RowError(headRowNo, null, "生效截止不能为空"));
        }
        if (validFrom != null && validTo != null && validTo.isBefore(validFrom))
        {
            errors.add(new RowError(headRowNo, null, "生效截止不能早于生效开始"));
        }
        String salespersonName = trimToNull(head.getSalespersonName());
        if (salespersonName == null)
        {
            errors.add(new RowError(headRowNo, null, "签约销售员不能为空"));
        }
        if (head.getTaxRate() != null
                && (head.getTaxRate().signum() < 0 || head.getTaxRate().compareTo(HUNDRED) > 0))
        {
            errors.add(new RowError(headRowNo, null, "合同税率应在 0~100 之间"));
        }

        Set<String> materialCodes = new LinkedHashSet<>();
        for (CustomerContractImportVO row : rows)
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

        List<CustomerContractLine> lines = new ArrayList<>();
        Set<String> seenCodes = new HashSet<>();
        for (int i = 0; i < rows.size(); i++)
        {
            CustomerContractImportVO row = rows.get(i);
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
            String key = code.toUpperCase(Locale.ROOT);
            if (!seenCodes.add(key))
            {
                errors.add(new RowError(rowNo, code, "同一份合约内物料料号重复"));
                continue;
            }
            Material material = materialByCode.get(key);
            if (material == null)
            {
                errors.add(new RowError(rowNo, code, "物料料号不存在或已删除"));
                continue;
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                errors.add(new RowError(rowNo, code, "物料已停用或淘汰，不能签订合约"));
                continue;
            }
            int errorsBefore = errors.size();
            if (row.getContractQty() == null || row.getContractQty().signum() <= 0)
            {
                errors.add(new RowError(rowNo, code, "合约数量必须大于 0"));
            }
            if (row.getContractPrice() == null || row.getContractPrice().signum() < 0)
            {
                errors.add(new RowError(rowNo, code, "合约单价不能为空或负数"));
            }
            String isTaxIncluded = normalizeFlag(row.getIsTaxIncluded());
            if (isTaxIncluded == null)
            {
                errors.add(new RowError(rowNo, code, "是否含税取值不合法（0未税 / 1含税）"));
            }
            String importForbidden = normalizeFlag(row.getImportForbidden());
            if (importForbidden == null)
            {
                errors.add(new RowError(rowNo, code, "是否禁止导入取值不合法（0允许 / 1禁止）"));
            }
            if (errors.size() > errorsBefore)
            {
                continue;
            }
            CustomerContractLine line = new CustomerContractLine();
            line.setMaterialId(material.getId());
            line.setContractQty(row.getContractQty());
            line.setContractPrice(row.getContractPrice());
            line.setIsTaxIncluded(isTaxIncluded);
            line.setImportForbidden(importForbidden);
            lines.add(line);
        }

        if (!errors.isEmpty())
        {
            return CustomerContractImportResult.failed(errors);
        }
        CustomerContract contract = new CustomerContract();
        contract.setCustomerId(customer.getId());
        contract.setContractNo(trimToNull(head.getContractNo()));
        contract.setSalespersonName(salespersonName);
        contract.setSignDate(signDate);
        contract.setValidFrom(validFrom);
        contract.setValidTo(validTo);
        contract.setCurrency(trimToNull(head.getCurrency()));
        contract.setPaymentTerm(trimToNull(head.getPaymentTerm()));
        contract.setDeliveryTerm(trimToNull(head.getDeliveryTerm()));
        contract.setTaxRate(head.getTaxRate());
        contract.setRemark(trimToNull(head.getRemark()));
        contract.setLines(lines);
        Long contractId = createContract(contract, operator);
        return CustomerContractImportResult.ok(contractId, contract.getSystemCode(),
                contract.getContractNo(), lines.size());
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

    /**
     * 是/否标记归一化：空值按 0 处理，非法值返回 null 由调用方报错。
     */
    private static String normalizeFlag(String value)
    {
        String flag = trimToNull(value);
        if (flag == null)
        {
            return "0";
        }
        String upper = flag.toUpperCase(Locale.ROOT);
        if ("1".equals(upper) || "是".equals(upper) || "Y".equals(upper) || "YES".equals(upper)
                || "TRUE".equals(upper) || "含税".equals(upper) || "禁止".equals(upper))
        {
            return "1";
        }
        if ("0".equals(upper) || "否".equals(upper) || "N".equals(upper) || "NO".equals(upper)
                || "FALSE".equals(upper) || "未税".equals(upper) || "允许".equals(upper))
        {
            return "0";
        }
        return null;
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
     * 写一条变更记录。
     * <p>
     * 与业务操作同一事务：留痕失败即整体回滚，审计缺失视为操作未发生。
     * 唯一例外是系统过期刷新（见 {@link #expireOverdueContracts()}），它不在业务事务内，失败只记日志。
     * </p>
     */
    private void recordChange(CustomerContract contract, String changeType, String beforeStatus, String afterStatus,
                              Object before, Object after, String summary, String operator)
    {
        CustomerContractChange change = new CustomerContractChange();
        change.setContractId(contract.getId());
        change.setContractCode(contract.getSystemCode());
        change.setChangeType(changeType);
        change.setBeforeStatus(beforeStatus);
        change.setAfterStatus(afterStatus);
        change.setBeforeData(toJson(before, contract, changeType, "beforeData"));
        change.setAfterData(toJson(after, contract, changeType, "afterData"));
        change.setChangeSummary(truncate(summary));
        change.setOperator(StringUtils.hasText(operator) ? operator : SYSTEM_OPERATOR);
        change.setOperateTime(new Date());
        change.setCreateBy(operator);
        change.setUpdateBy(operator);
        contractChangeMapper.insert(change);
    }

    /**
     * 合约头 + 明细行摘要快照；lines 为空时只记头信息（状态类变更）。
     */
    private Map<String, Object> snapshot(CustomerContract contract, List<CustomerContractLine> lines)
    {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("systemCode", contract.getSystemCode());
        data.put("contractNo", contract.getContractNo());
        data.put("customerId", contract.getCustomerId());
        data.put("customerCode", contract.getCustomerCode());
        data.put("customerName", contract.getCustomerName());
        data.put("salespersonName", contract.getSalespersonName());
        data.put("signDate", contract.getSignDate() == null ? null : contract.getSignDate().toString());
        data.put("validFrom", contract.getValidFrom() == null ? null : contract.getValidFrom().toString());
        data.put("validTo", contract.getValidTo() == null ? null : contract.getValidTo().toString());
        data.put("currency", contract.getCurrency());
        data.put("paymentTerm", contract.getPaymentTerm());
        data.put("deliveryTerm", contract.getDeliveryTerm());
        data.put("taxRate", contract.getTaxRate());
        data.put("contractStatus", contract.getContractStatus());
        data.put("lineCount", lines == null ? 0 : lines.size());
        if (lines != null)
        {
            List<Map<String, Object>> lineSnapshots = new ArrayList<>();
            for (CustomerContractLine line : lines)
            {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("lineNo", line.getLineNo());
                item.put("materialCode", line.getMaterialCode());
                item.put("materialName", line.getMaterialName());
                item.put("contractQty", line.getContractQty());
                item.put("contractPrice", line.getContractPrice());
                item.put("isTaxIncluded", line.getIsTaxIncluded());
                item.put("importForbidden", line.getImportForbidden());
                lineSnapshots.add(item);
            }
            data.put("lines", lineSnapshots);
        }
        return data;
    }

    /**
     * 草稿修改摘要：逐字段对比，明细只记行数变化（行级差异在 before/after 快照里）。
     */
    private String describeHeaderDiff(CustomerContract before, CustomerContract after,
                                      int beforeLineCount, int afterLineCount)
    {
        List<String> diffs = new ArrayList<>();
        appendDiff(diffs, "合同编号", before.getContractNo(), after.getContractNo());
        appendDiff(diffs, "客户", before.getCustomerCode(), after.getCustomerCode());
        appendDiff(diffs, "签约销售员", before.getSalespersonName(), after.getSalespersonName());
        appendDiff(diffs, "签约日期", before.getSignDate(), after.getSignDate());
        appendDiff(diffs, "生效开始", before.getValidFrom(), after.getValidFrom());
        appendDiff(diffs, "生效截止", before.getValidTo(), after.getValidTo());
        appendDiff(diffs, "币种", before.getCurrency(), after.getCurrency());
        appendDiff(diffs, "付款条件", before.getPaymentTerm(), after.getPaymentTerm());
        appendDiff(diffs, "交货条款", before.getDeliveryTerm(), after.getDeliveryTerm());
        appendDiff(diffs, "税率", before.getTaxRate(), after.getTaxRate());
        appendDiff(diffs, "备注", before.getRemark(), after.getRemark());
        if (beforeLineCount != afterLineCount)
        {
            diffs.add("明细 " + beforeLineCount + " → " + afterLineCount + " 行");
        }
        return diffs.isEmpty() ? "保存草稿（字段无变化）" : "修改：" + String.join("；", diffs);
    }

    private void appendDiff(List<String> diffs, String label, Object before, Object after)
    {
        String oldValue = before == null ? "" : String.valueOf(before);
        String newValue = after == null ? "" : String.valueOf(after);
        if (!oldValue.equals(newValue))
        {
            diffs.add(label + " " + (oldValue.isEmpty() ? "空" : oldValue)
                    + " → " + (newValue.isEmpty() ? "空" : newValue));
        }
    }

    /**
     * 将已过有效截止日的 ACTIVE 合约刷新为 EXPIRED 并逐条留痕。
     * <p>
     * 用「查询待过期 + where status='ACTIVE' 条件更新」替代整批 update：
     * 并发刷新时只有 affected &gt; 0 的一方写记录，不会重复留痕；
     * 该方法运行在列表查询路径上，留痕失败只记日志，不阻断查询。
     * </p>
     */
    private void expireOverdueContracts()
    {
        List<CustomerContract> overdue = contractMapper.selectList(new LambdaQueryWrapper<CustomerContract>()
                .select(CustomerContract::getId, CustomerContract::getSystemCode, CustomerContract::getCustomerId,
                        CustomerContract::getCustomerCode, CustomerContract::getContractStatus,
                        CustomerContract::getValidFrom, CustomerContract::getValidTo)
                .eq(CustomerContract::getContractStatus, STATUS_ACTIVE)
                .lt(CustomerContract::getValidTo, LocalDate.now()));
        for (CustomerContract contract : overdue)
        {
            int updated = contractMapper.update(null, new LambdaUpdateWrapper<CustomerContract>()
                    .eq(CustomerContract::getId, contract.getId())
                    .eq(CustomerContract::getContractStatus, STATUS_ACTIVE)
                    .set(CustomerContract::getContractStatus, STATUS_EXPIRED)
                    .set(CustomerContract::getGmtModified, new Date()));
            if (updated == 0)
            {
                continue;
            }
            contract.setContractStatus(STATUS_EXPIRED);
            try
            {
                recordChange(contract, CHANGE_EXPIRE, STATUS_ACTIVE, STATUS_EXPIRED,
                        null, null,
                        "合约状态 ACTIVE → EXPIRED（有效期至 " + contract.getValidTo() + "）", SYSTEM_OPERATOR);
            }
            catch (Exception e)
            {
                log.warn("客户合约过期留痕失败：contractId={}, code={}", contract.getId(), contract.getSystemCode(), e);
            }
        }
    }

    /**
     * 快照序列化。
     * <p>
     * 失败时返回 null 而不是 toString：before_data/after_data 是 json 列，写入非 JSON 文本会让
     * 整条留痕 insert 报错、连带回滚业务操作——丢一份快照远好于丢一次业务成功。
     * </p>
     */
    private String toJson(Object value, CustomerContract contract, String changeType, String snapshotName)
    {
        if (value == null)
        {
            return null;
        }
        try
        {
            return objectMapper.writeValueAsString(value);
        }
        catch (Exception e)
        {
            log.warn("客户合约变更快照序列化失败，按空快照记录：contractId={}, code={}, changeType={}, snapshot={}",
                    contract.getId(), contract.getSystemCode(), changeType, snapshotName, e);
            return null;
        }
    }

    private static String truncate(String text)
    {
        if (text == null || text.length() <= SUMMARY_MAX_LENGTH)
        {
            return text;
        }
        return text.substring(0, SUMMARY_MAX_LENGTH);
    }

    private void validateHeader(CustomerContract contract)
    {
        if (contract.getCustomerId() == null)
        {
            throw new ServiceException("客户不能为空");
        }
        if (contract.getSignDate() == null)
        {
            contract.setSignDate(LocalDate.now());
        }
        if (contract.getValidFrom() == null || contract.getValidTo() == null)
        {
            throw new ServiceException("合约生效开始与截止日期不能为空");
        }
        if (contract.getValidTo().isBefore(contract.getValidFrom()))
        {
            throw new ServiceException("合约截止日期不能早于生效开始日期");
        }
        if (contract.getSalespersonName() == null || contract.getSalespersonName().isBlank())
        {
            throw new ServiceException("签约销售员不能为空");
        }
    }

    private Customer requireCustomer(Long customerId)
    {
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已删除");
        }
        return customer;
    }

    private void applyCustomerSnapshot(CustomerContract contract, Customer customer)
    {
        contract.setCustomerCode(customer.getCustomerCode());
        contract.setCustomerName(customer.getCustomerName());
        if (!StringUtils.hasText(contract.getCurrency()))
        {
            contract.setCurrency(StringUtils.hasText(customer.getCurrency()) ? customer.getCurrency() : "CNY");
        }
        if (!StringUtils.hasText(contract.getPaymentTerm()))
        {
            contract.setPaymentTerm(customer.getPaymentTerm());
        }
        if (contract.getTaxRate() == null)
        {
            contract.setTaxRate(customer.getTaxRate() == null ? DEFAULT_TAX_RATE : customer.getTaxRate());
        }
        contract.setTaxRate(contract.getTaxRate().setScale(2, RoundingMode.HALF_UP));
        if (StringUtils.hasText(contract.getContractNo()))
        {
            contract.setContractNo(contract.getContractNo().trim());
        }
        else
        {
            contract.setContractNo(null);
        }
    }

    /**
     * 校验明细行并填充物料快照/行号；返回可插入的行列表。
     */
    private List<CustomerContractLine> prepareLines(List<CustomerContractLine> lines, Long contractId)
    {
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("合约明细不能为空");
        }
        List<Long> materialIds = lines.stream().map(CustomerContractLine::getMaterialId).filter(Objects::nonNull)
                .distinct().toList();
        if (materialIds.isEmpty())
        {
            throw new ServiceException("合约明细物料不能为空");
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(materialIds);
        List<Long> unitIds = materials.values().stream().map(Material::getBaseUnitId).filter(Objects::nonNull)
                .distinct().toList();
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(unitIds);

        int lineNo = 10;
        Map<Long, Integer> firstRowByMaterial = new LinkedHashMap<>();
        for (CustomerContractLine line : lines)
        {
            if (line == null)
            {
                throw new ServiceException("合约明细行不能为空");
            }
            Material material = line.getMaterialId() == null ? null : materials.get(line.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除", lineNo / 10));
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】已停用或淘汰，不能签订合约",
                        lineNo / 10, material.getMaterialCode()));
            }
            Integer firstRow = firstRowByMaterial.putIfAbsent(material.getId(), lineNo / 10);
            if (firstRow != null)
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】与第 %d 行重复，同一合约内不允许重复料号",
                        lineNo / 10, material.getMaterialCode(), firstRow));
            }
            if (line.getContractQty() == null || line.getContractQty().signum() <= 0)
            {
                throw new ServiceException(String.format("第 %d 行合约数量必须大于 0", lineNo / 10));
            }
            if (line.getContractPrice() == null || line.getContractPrice().signum() < 0)
            {
                throw new ServiceException(String.format("第 %d 行合约单价不能为空或负数", lineNo / 10));
            }
            line.setId(null);
            line.setContractId(contractId);
            line.setLineNo(lineNo);
            line.setMaterialCode(material.getMaterialCode());
            line.setMaterialName(material.getMaterialName());
            line.setSpecModel(material.getSpecModel());
            line.setBaseUnitId(material.getBaseUnitId());
            line.setBaseUom(material.getBaseUnitId() == null ? null : unitNames.get(material.getBaseUnitId()));
            line.setContractQty(line.getContractQty().setScale(4, RoundingMode.HALF_UP));
            line.setContractPrice(line.getContractPrice().setScale(6, RoundingMode.HALF_UP));
            if (!StringUtils.hasText(line.getIsTaxIncluded()))
            {
                line.setIsTaxIncluded("0");
            }
            lineNo += 10;
        }
        return lines;
    }

    private List<CustomerContractLine> selectLines(Long contractId, boolean withUsage)
    {
        List<CustomerContractLine> lines = lineMapper.selectList(
                new LambdaQueryWrapper<CustomerContractLine>()
                        .eq(CustomerContractLine::getContractId, contractId)
                        .orderByAsc(CustomerContractLine::getLineNo));
        if (withUsage)
        {
            for (CustomerContractLine line : lines)
            {
                BigDecimal occupied = nvl(lineMapper.sumOrderedQty(line.getId()));
                line.setOccupiedQty(occupied);
                line.setAvailableQty(nvl(line.getContractQty()).subtract(occupied));
            }
        }
        return lines;
    }

    /**
     * 未税单价：含税单价按合约税率还原，口径与 ContractQuotaValidator#assertPriceMatches 完全一致（6 位小数）。
     */
    private static BigDecimal exclUnitPrice(ContractLineOption option)
    {
        BigDecimal price = nvl(option.getContractPrice());
        if ("1".equals(option.getIsTaxIncluded()))
        {
            BigDecimal divisor = BigDecimal.ONE.add(nvl(option.getTaxRate()).divide(HUNDRED, 6, RoundingMode.HALF_UP));
            return price.divide(divisor, 6, RoundingMode.HALF_UP);
        }
        return price.setScale(6, RoundingMode.HALF_UP);
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }
}
