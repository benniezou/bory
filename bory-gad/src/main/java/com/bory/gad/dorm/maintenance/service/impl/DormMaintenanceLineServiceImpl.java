package com.bory.gad.dorm.maintenance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceConstants;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.domain.DormMaintenanceLine;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineReplaceRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineRequest;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceLineMapper;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceMapper;
import com.bory.gad.dorm.maintenance.service.IDormMaintenanceLineService;
import com.bory.gad.dorm.maintenance.vo.DormMaintenanceLineVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 宿舍维修费用明细编排：表无 company_id，父维修单校验公司归属；
 * 仅待受理/已指派/维修中(REPORTED/ASSIGNED/IN_PROGRESS)状态的维修单可维护明细；
 * 行号在维修单内唯一（未传时新增按最大行号+1、整体替换按序号自动编号）。
 */
@Service
public class DormMaintenanceLineServiceImpl implements IDormMaintenanceLineService {

    private static final String LINE_BIZ = DormMaintenanceConstants.BIZ_MAINTENANCE_LINE;

    private final DormMaintenanceLineTxService txService;

    private final DormMaintenanceLineMapper lineMapper;

    private final DormMaintenanceMapper maintenanceMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormMaintenanceLineServiceImpl(DormMaintenanceLineTxService txService,
                                          DormMaintenanceLineMapper lineMapper,
                                          DormMaintenanceMapper maintenanceMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.maintenanceMapper = maintenanceMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormMaintenanceLineVO> page(DormMaintenanceLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormMaintenanceSupport.requireCompany(query.getCompanyId());
        Long maintenanceId = ValueFormats.requireId(query.getMaintenanceId(), "维修单ID");
        requireMaintenance(companyId, maintenanceId);
        long pageNum = DormMaintenanceSupport.pageNum(query.getPageNum());
        long pageSize = DormMaintenanceSupport.pageSize(query.getPageSize());
        Page<DormMaintenanceLine> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormMaintenanceLine>lambdaQuery()
                .eq(DormMaintenanceLine::getMaintenanceId, maintenanceId)
                .eq(StringUtils.hasText(query.getLineType()), DormMaintenanceLine::getLineType,
                        DormMaintenanceSupport.normalizeOptionalOrNull(query.getLineType(),
                                DormMaintenanceConstants.LINE_TYPES, "费用类型"));
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(DormMaintenanceLine::getItemName, query.getKeyword().trim());
        }
        wrapper.orderByAsc(DormMaintenanceLine::getLineNo).orderByAsc(DormMaintenanceLine::getId);
        IPage<DormMaintenanceLine> source = lineMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormMaintenanceLineVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormMaintenanceLine> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormMaintenanceLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormMaintenanceSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        DormMaintenanceLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        requireMaintenance(resolvedCompanyId, line.getMaintenanceId());
        return toVO(line);
    }

    @Override
    public String add(DormMaintenanceLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormMaintenanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long maintenanceId = ValueFormats.requireId(request.getMaintenanceId(), "维修单ID");
        DormMaintenanceLine line = normalizeFields(request, null);
        String reason = DormMaintenanceSupport.reasonOrDefault(request.getReason(),
                DormMaintenanceConstants.DEFAULT_LINE_ADD_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(LINE_BIZ);
        parts.add(DormMaintenanceConstants.ACTION_ADD);
        parts.add(DormMaintenanceSupport.str(companyId));
        parts.add(DormMaintenanceSupport.str(maintenanceId));
        appendLineFields(parts, line);
        parts.add(reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormMaintenance maintenance = requireMaintenance(companyId, maintenanceId);
        assertEditable(maintenance);
        if (line.getLineNo() == null) {
            List<DormMaintenanceLine> existing = lineMapper.selectList(
                    Wrappers.<DormMaintenanceLine>lambdaQuery()
                            .eq(DormMaintenanceLine::getMaintenanceId, maintenanceId));
            int max = 0;
            if (existing != null) {
                for (DormMaintenanceLine item : existing) {
                    if (item.getLineNo() != null && item.getLineNo() > max) {
                        max = item.getLineNo();
                    }
                }
            }
            line.setLineNo(max + 1);
        } else {
            Long count = lineMapper.selectCount(Wrappers.<DormMaintenanceLine>lambdaQuery()
                    .eq(DormMaintenanceLine::getMaintenanceId, maintenanceId)
                    .eq(DormMaintenanceLine::getLineNo, line.getLineNo()));
            if (count != null && count > 0L) {
                throw new ServiceException("费用明细行号已存在：" + line.getLineNo());
            }
        }
        Long id = txService.add(maintenance, line, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormMaintenanceLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormMaintenanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        DormMaintenanceLine fields = normalizeFields(request, null);
        String reason = DormMaintenanceSupport.reasonOrDefault(request.getReason(),
                DormMaintenanceConstants.DEFAULT_LINE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(LINE_BIZ);
        parts.add(DormMaintenanceConstants.ACTION_UPDATE);
        parts.add(DormMaintenanceSupport.str(companyId));
        parts.add(DormMaintenanceSupport.str(lineId));
        appendLineFields(parts, fields);
        parts.add(reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenanceLine current = lineMapper.selectById(lineId);
        if (current == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        if (request.getMaintenanceId() != null
                && !request.getMaintenanceId().equals(current.getMaintenanceId())) {
            throw new ServiceException("费用明细所属维修单不允许修改");
        }
        DormMaintenance maintenance = requireMaintenance(companyId, current.getMaintenanceId());
        assertEditable(maintenance);
        if (fields.getLineNo() == null) {
            fields.setLineNo(current.getLineNo());
        }
        Long count = lineMapper.selectCount(Wrappers.<DormMaintenanceLine>lambdaQuery()
                .eq(DormMaintenanceLine::getMaintenanceId, maintenance.getId())
                .eq(DormMaintenanceLine::getLineNo, fields.getLineNo())
                .ne(DormMaintenanceLine::getId, current.getId()));
        if (count != null && count > 0L) {
            throw new ServiceException("费用明细行号已存在：" + fields.getLineNo());
        }
        DormMaintenanceLine patch = DormMaintenanceSupport.copyLine(current);
        applyFields(patch, fields);
        txService.update(maintenance, current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormMaintenanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "费用明细ID");
        String reason = DormMaintenanceSupport.reasonOrDefault(null,
                DormMaintenanceConstants.DEFAULT_LINE_DELETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(LINE_BIZ,
                DormMaintenanceConstants.ACTION_DELETE, DormMaintenanceSupport.str(resolvedCompanyId),
                DormMaintenanceSupport.str(lineId), reason));
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormMaintenanceLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("费用明细不存在或无权访问");
        }
        DormMaintenance maintenance = requireMaintenance(resolvedCompanyId, line.getMaintenanceId());
        assertEditable(maintenance);
        txService.delete(maintenance, line, reason, operator, key, fingerprint);
    }

    @Override
    public int replace(DormMaintenanceLineReplaceRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormMaintenanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long maintenanceId = ValueFormats.requireId(request.getMaintenanceId(), "维修单ID");
        List<DormMaintenanceLine> lines = normalizeItems(request.getItems());
        String reason = DormMaintenanceSupport.reasonOrDefault(request.getReason(),
                DormMaintenanceConstants.DEFAULT_LINE_REPLACE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        List<String> parts = new ArrayList<>();
        parts.add(LINE_BIZ);
        parts.add(DormMaintenanceConstants.ACTION_REPLACE);
        parts.add(DormMaintenanceSupport.str(companyId));
        parts.add(DormMaintenanceSupport.str(maintenanceId));
        parts.add(DormMaintenanceSupport.str(lines.size()));
        for (DormMaintenanceLine line : lines) {
            appendLineFields(parts, line);
        }
        parts.add(reason);
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(LINE_BIZ, key, fingerprint);
        if (replayed != null) {
            Long count = lineMapper.selectCount(Wrappers.<DormMaintenanceLine>lambdaQuery()
                    .eq(DormMaintenanceLine::getMaintenanceId, maintenanceId));
            return count == null ? 0 : count.intValue();
        }
        DormMaintenance maintenance = requireMaintenance(companyId, maintenanceId);
        assertEditable(maintenance);
        return txService.replace(maintenance, lines, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormMaintenance requireMaintenance(Long companyId, Long maintenanceId) {
        DormMaintenance maintenance = maintenanceMapper.selectById(maintenanceId);
        if (maintenance == null || !companyId.equals(maintenance.getCompanyId())) {
            throw new ServiceException("维修单不存在或无权访问");
        }
        return maintenance;
    }

    private static void assertEditable(DormMaintenance maintenance) {
        if (!DormMaintenanceConstants.isEditable(maintenance.getStatus())) {
            throw new ServiceException("仅待受理/已指派/维修中状态的维修单可维护费用明细");
        }
    }

    private static List<DormMaintenanceLine> normalizeItems(List<DormMaintenanceLineRequest> requests) {
        List<DormMaintenanceLine> lines = new ArrayList<>();
        if (requests == null) {
            return lines;
        }
        Set<Integer> lineNos = new HashSet<>();
        int index = 0;
        for (DormMaintenanceLineRequest request : requests) {
            if (request == null) {
                throw new ServiceException("费用明细不能为空");
            }
            index++;
            DormMaintenanceLine line = normalizeFields(request, index);
            if (!lineNos.add(line.getLineNo())) {
                throw new ServiceException("费用明细行号重复：" + line.getLineNo());
            }
            lines.add(line);
        }
        return lines;
    }

    private static DormMaintenanceLine normalizeFields(DormMaintenanceLineRequest request, Integer defaultLineNo) {
        DormMaintenanceLine line = new DormMaintenanceLine();
        Integer lineNo = request.getLineNo() != null ? request.getLineNo() : defaultLineNo;
        if (lineNo != null && lineNo <= 0) {
            throw new ServiceException("费用明细行号必须大于 0");
        }
        line.setLineNo(lineNo);
        line.setLineType(DormMaintenanceSupport.normalizeRequired(request.getLineType(),
                DormMaintenanceConstants.LINE_TYPES, "费用类型"));
        line.setItemName(ValueFormats.requireText(request.getItemName(), "项目名称",
                DormMaintenanceConstants.ITEM_NAME_MAX_LEN));
        line.setSpecification(ValueFormats.trimToNull(request.getSpecification(),
                DormMaintenanceConstants.SPECIFICATION_MAX_LEN, "规格型号"));
        BigDecimal quantity = request.getQuantity() == null
                ? BigDecimal.ONE : ValueFormats.requirePositive(request.getQuantity(), "数量");
        line.setQuantity(quantity);
        line.setUnitCode(ValueFormats.trimToNull(request.getUnitCode(),
                DormMaintenanceConstants.UNIT_CODE_MAX_LEN, "单位编码"));
        BigDecimal unitPrice = DormMaintenanceSupport.optionalNotNegative(request.getUnitPrice(), "单价");
        line.setUnitPrice(unitPrice);
        BigDecimal amount = request.getAmount() == null
                ? BigDecimal.ZERO : ValueFormats.requireNotNegative(request.getAmount(), "金额");
        line.setAmount(amount);
        String currencyCode = DormMaintenanceSupport.normalizeCurrency(request.getCurrencyCode());
        line.setCurrencyCode(currencyCode);
        DormMaintenanceSupport.checkOptionalId(request.getSupplierId(), "供应商ID");
        line.setSupplierId(request.getSupplierId());
        line.setRemark(ValueFormats.trimToNull(request.getRemark(),
                DormMaintenanceConstants.LINE_REMARK_MAX_LEN, "备注"));
        if ((unitPrice != null || amount.compareTo(BigDecimal.ZERO) > 0) && currencyCode == null) {
            throw new ServiceException("存在单价或金额时必须填写币种");
        }
        return line;
    }

    private static void applyFields(DormMaintenanceLine target, DormMaintenanceLine source) {
        target.setLineNo(source.getLineNo());
        target.setLineType(source.getLineType());
        target.setItemName(source.getItemName());
        target.setSpecification(source.getSpecification());
        target.setQuantity(source.getQuantity());
        target.setUnitCode(source.getUnitCode());
        target.setUnitPrice(source.getUnitPrice());
        target.setAmount(source.getAmount());
        target.setCurrencyCode(source.getCurrencyCode());
        target.setSupplierId(source.getSupplierId());
        target.setRemark(source.getRemark());
    }

    private static void appendLineFields(List<String> parts, DormMaintenanceLine line) {
        parts.add(DormMaintenanceSupport.str(line.getLineNo()));
        parts.add(line.getLineType());
        parts.add(line.getItemName());
        parts.add(line.getSpecification());
        parts.add(DormMaintenanceSupport.decimal(line.getQuantity()));
        parts.add(line.getUnitCode());
        parts.add(DormMaintenanceSupport.decimal(line.getUnitPrice()));
        parts.add(DormMaintenanceSupport.decimal(line.getAmount()));
        parts.add(line.getCurrencyCode());
        parts.add(DormMaintenanceSupport.str(line.getSupplierId()));
        parts.add(line.getRemark());
    }

    private DormMaintenanceLineVO toVO(DormMaintenanceLine line) {
        DormMaintenanceLineVO vo = new DormMaintenanceLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setMaintenanceId(ValueFormats.id(line.getMaintenanceId()));
        vo.setLineNo(line.getLineNo());
        vo.setLineType(line.getLineType());
        vo.setItemName(line.getItemName());
        vo.setSpecification(line.getSpecification());
        vo.setQuantity(ValueFormats.decimal(line.getQuantity()));
        vo.setUnitCode(line.getUnitCode());
        vo.setUnitPrice(ValueFormats.decimal(line.getUnitPrice()));
        vo.setAmount(ValueFormats.decimal(line.getAmount()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setSupplierId(ValueFormats.id(line.getSupplierId()));
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }
}
