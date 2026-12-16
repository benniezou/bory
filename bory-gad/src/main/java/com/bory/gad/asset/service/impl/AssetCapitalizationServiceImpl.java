package com.bory.gad.asset.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetCapitalization;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetPurchaseRelation;
import com.bory.gad.asset.domain.dto.AssetCapitalizationConfirmDTO;
import com.bory.gad.asset.domain.dto.AssetCapitalizationQuery;
import com.bory.gad.asset.domain.dto.AssetCapitalizationSourceCommand;
import com.bory.gad.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.gad.asset.domain.vo.AssetCapitalizationVO;
import com.bory.gad.asset.mapper.AssetCapitalizationMapper;
import com.bory.gad.asset.service.IAssetCapitalizationService;
import com.bory.gad.asset.service.IAssetInfoService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 待转固池服务实现
 * <p>口径（design §4.1/§4.2）：一行 = 一条收货明细（receipt_item_id 为幂等根）；
 * 合格数量 ≤ 0 的行不入池；收货作废时存在已转固行则拒绝，否则物理删除池行。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Service
public class AssetCapitalizationServiceImpl implements IAssetCapitalizationService
{
    private static final Logger log = LoggerFactory.getLogger(AssetCapitalizationServiceImpl.class);

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_PARTIAL = "PARTIAL";
    private static final String STATUS_CONFIRMED = "CONFIRMED";
    private static final String STATUS_DISCARDED = "DISCARDED";
    private static final String RULE_CODE_CAPITALIZATION = "ASSET_CAPITALIZATION";

    @Autowired
    private AssetCapitalizationMapper capitalizationMapper;

    @Autowired
    private IAssetInfoService assetInfoService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int onReceiptConfirmed(AssetCapitalizationSourceCommand command)
    {
        if (command == null || command.getReceiptId() == null
                || command.getLines() == null || command.getLines().isEmpty())
        {
            return 0;
        }
        int inserted = 0;
        for (AssetCapitalizationSourceCommand.Line line : command.getLines())
        {
            if (line == null || line.getReceiptItemId() == null || line.getMaterialId() == null
                    || line.getQualifiedQty() == null || line.getQualifiedQty().signum() <= 0)
            {
                continue;
            }
            // 幂等预检：重试/重复确认时该收货行已有池行，直接跳过
            if (capitalizationMapper.selectCount(new LambdaQueryWrapper<AssetCapitalization>()
                    .eq(AssetCapitalization::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                    .eq(AssetCapitalization::getReceiptItemId, line.getReceiptItemId())) > 0)
            {
                log.info("收货行[{}]已存在待转固记录，跳过", line.getReceiptItemId());
                continue;
            }
            AssetCapitalization row = new AssetCapitalization();
            row.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
            row.setCapitalizationNo(businessCodeService.generate(RULE_CODE_CAPITALIZATION));
            row.setReceiptId(command.getReceiptId());
            row.setReceiptNo(command.getReceiptNo());
            row.setReceiptItemId(line.getReceiptItemId());
            row.setPoId(command.getPoId());
            row.setPoNo(command.getPoNo());
            row.setPoItemId(line.getPoItemId());
            row.setSupplierId(command.getSupplierId());
            row.setSupplierName(command.getSupplierName());
            row.setMaterialId(line.getMaterialId());
            row.setMaterialCode(line.getMaterialCode());
            row.setMaterialName(line.getMaterialName());
            row.setSpecModel(line.getSpecModel());
            row.setUnitName(line.getUnitName());
            row.setAssetCategory(line.getAssetCategory());
            row.setQualifiedQty(line.getQualifiedQty());
            row.setCapitalizedQty(BigDecimal.ZERO);
            row.setUnitPrice(line.getUnitPrice() == null ? BigDecimal.ZERO : line.getUnitPrice());
            row.setReceiptDate(command.getReceiptDate());
            row.setCapitalStatus(STATUS_PENDING);
            try
            {
                capitalizationMapper.insert(row);
                inserted++;
            }
            catch (DuplicateKeyException e)
            {
                // 预检与 insert 之间的并发窗口：仅 uk_cap_receipt_item 冲突视为重复确认
                // （uk_cap_no 冲突说明取号异常，必须上抛，不能静默丢行）
                if (e.getMessage() != null && e.getMessage().contains("uk_cap_receipt_item"))
                {
                    log.info("收货行[{}]并发重复入池，已忽略", line.getReceiptItemId());
                }
                else
                {
                    throw new ServiceException("待转固单号冲突，请重试");
                }
            }
        }
        return inserted;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onReceiptCancelled(Long receiptId)
    {
        if (receiptId == null)
        {
            throw new ServiceException("收货单不能为空");
        }
        // 加锁当前读：锁住该收货单全部池行，与转固确认的 selectByIdForUpdate 串行。
        // 不能用普通 count（RR 隔离级别下读的是事务首次快照，看不到并发转固提交的行）。
        List<AssetCapitalization> poolRows = capitalizationMapper.selectList(
                new LambdaQueryWrapper<AssetCapitalization>()
                        .eq(AssetCapitalization::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                        .eq(AssetCapitalization::getReceiptId, receiptId)
                        .last("FOR UPDATE"));
        long capitalized = poolRows.stream()
                .filter(row -> row.getCapitalizedQty() != null && row.getCapitalizedQty().signum() > 0)
                .count();
        if (capitalized > 0)
        {
            throw new ServiceException("收货单已转固 " + capitalized + " 行资产，请先处理资产后再作废");
        }
        capitalizationMapper.delete(new LambdaQueryWrapper<AssetCapitalization>()
                .eq(AssetCapitalization::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetCapitalization::getReceiptId, receiptId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Long> confirm(Long id, AssetCapitalizationConfirmDTO dto)
    {
        AssetCapitalization pool = capitalizationMapper.selectByIdForUpdate(id);
        if (pool == null)
        {
            throw new ServiceException("待转固记录不存在或已被作废：" + id);
        }
        if (!STATUS_PENDING.equals(pool.getCapitalStatus()) && !STATUS_PARTIAL.equals(pool.getCapitalStatus()))
        {
            throw new ServiceException("当前状态不允许转固：" + pool.getCapitalStatus());
        }
        BigDecimal qty = dto.getQty() == null ? BigDecimal.ZERO : dto.getQty();
        if (qty.signum() <= 0 || qty.stripTrailingZeros().scale() > 0)
        {
            throw new ServiceException("转固数量必须为正整数");
        }
        BigDecimal capitalizedNow = pool.getCapitalizedQty() == null ? BigDecimal.ZERO : pool.getCapitalizedQty();
        BigDecimal remain = pool.getQualifiedQty().subtract(capitalizedNow);
        if (qty.compareTo(remain) > 0)
        {
            throw new ServiceException("转固数量超过剩余可转固量：" + remain.stripTrailingZeros().toPlainString());
        }
        if (StringUtils.isEmpty(pool.getAssetCategory()))
        {
            throw new ServiceException("待转固记录缺少资产大类，请先在采购订单行补资产标识");
        }

        int units = qty.intValueExact();
        List<Long> assetIds = new ArrayList<>(units);
        for (int i = 1; i <= units; i++)
        {
            AssetInfoSaveDTO saveDTO = buildAssetDTO(pool, dto, units, i);
            assetIds.add(assetInfoService.insertAsset(saveDTO));
        }

        BigDecimal capitalizedAfter = capitalizedNow.add(qty);
        String statusAfter = capitalizedAfter.compareTo(pool.getQualifiedQty()) >= 0
                ? STATUS_CONFIRMED : STATUS_PARTIAL;
        if (capitalizationMapper.update(null, new LambdaUpdateWrapper<AssetCapitalization>()
                .eq(AssetCapitalization::getId, pool.getId())
                .set(AssetCapitalization::getCapitalizedQty, capitalizedAfter)
                .set(AssetCapitalization::getCapitalStatus, statusAfter)
                .set(AssetCapitalization::getLastAssetId, assetIds.get(assetIds.size() - 1))
                .set(AssetCapitalization::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetCapitalization::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetCapitalization::getGmtModified, new Date())) <= 0)
        {
            throw new ServiceException("待转固记录回写失败：" + pool.getId());
        }
        pool.setCapitalizedQty(capitalizedAfter);
        pool.setCapitalStatus(statusAfter);
        pool.setLastAssetId(assetIds.get(assetIds.size() - 1));
        return assetIds;
    }

    private AssetInfoSaveDTO buildAssetDTO(AssetCapitalization pool, AssetCapitalizationConfirmDTO dto,
            int units, int index)
    {
        AssetInfoSaveDTO saveDTO = new AssetInfoSaveDTO();
        String baseName = StringUtils.isNotEmpty(dto.getAssetName()) ? dto.getAssetName().trim()
                : pool.getMaterialName();
        // 同规格多台时追加序号，避免台账出现 N 行同名同规格无法区分；
        // 名称列上限 128，超长时截断主体，保证序号不被截掉。
        String suffix = units > 1 ? String.format("-%02d", index) : "";
        if (baseName != null && baseName.length() + suffix.length() > 128)
        {
            baseName = baseName.substring(0, 128 - suffix.length());
        }
        saveDTO.setAssetName(baseName == null ? null : baseName + suffix);
        saveDTO.setAssetCategory(pool.getAssetCategory());
        // 池表快照列比资产主档列宽（spec_model 255→128、unit_name 32→20），落库前按目标列宽截断
        String specModel = StringUtils.isNotEmpty(dto.getSpecModel()) ? dto.getSpecModel() : pool.getSpecModel();
        saveDTO.setSpecModel(truncate(specModel, 128));
        // 多台共用同一个序列号会写出重复台账数据：序列号只对单台透传，多台留空待逐台补录
        saveDTO.setSerialNo(units > 1 ? null : dto.getSerialNo());
        saveDTO.setBrand(dto.getBrand());
        saveDTO.setUnit(truncate(pool.getUnitName(), 20));
        saveDTO.setPurchaseDate(pool.getReceiptDate());
        saveDTO.setEnableDate(dto.getEnableDate());
        // 采购收货转固默认按内购（国内采购），转固弹窗可改为外购/投入
        saveDTO.setAcquisitionType(StringUtils.isEmpty(dto.getAcquisitionType())
                ? AssetConstants.DEFAULT_ACQUISITION_TYPE : dto.getAcquisitionType());
        saveDTO.setOriginalValue(pool.getUnitPrice());
        saveDTO.setResidualRate(dto.getResidualRate());
        saveDTO.setUsefulLifeMonths(dto.getUsefulLifeMonths());
        saveDTO.setDepreciationMethod(dto.getDepreciationMethod());
        saveDTO.setDeptId(dto.getDeptId());
        saveDTO.setCustodianId(dto.getCustodianId());
        saveDTO.setSiteId(dto.getSiteId());
        AssetPurchaseRelation relation = new AssetPurchaseRelation();
        relation.setPurchaseOrderId(pool.getPoId());
        relation.setPurchaseOrderNo(pool.getPoNo());
        relation.setReceiptId(pool.getReceiptId());
        relation.setReceiptNo(pool.getReceiptNo());
        relation.setReceiptItemId(pool.getReceiptItemId());
        relation.setCapitalizationId(pool.getId());
        relation.setSupplierId(pool.getSupplierId());
        relation.setSupplierName(pool.getSupplierName());
        relation.setUnitPrice(pool.getUnitPrice());
        relation.setWarrantyExpireDate(dto.getWarrantyExpireDate());
        saveDTO.setPurchaseRelation(relation);
        return saveDTO;
    }

    /** 目标列宽安全截断（池表快照列宽大于资产主档列宽） */
    private static String truncate(String value, int maxLength)
    {
        return value != null && value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void discard(Long id, String reason)
    {
        AssetCapitalization pool = capitalizationMapper.selectByIdForUpdate(id);
        if (pool == null)
        {
            throw new ServiceException("待转固记录不存在或已被作废：" + id);
        }
        if (pool.getCapitalizedQty() != null && pool.getCapitalizedQty().signum() > 0)
        {
            throw new ServiceException("已部分转固的记录不允许放弃，请先处理已生成的资产");
        }
        if (capitalizationMapper.update(null, new LambdaUpdateWrapper<AssetCapitalization>()
                .eq(AssetCapitalization::getId, id)
                .set(AssetCapitalization::getCapitalStatus, STATUS_DISCARDED)
                .set(AssetCapitalization::getDiscardReason, reason)
                .set(AssetCapitalization::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetCapitalization::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetCapitalization::getGmtModified, new Date())) <= 0)
        {
            throw new ServiceException("待转固记录回写失败：" + id);
        }
        pool.setCapitalStatus(STATUS_DISCARDED);
        pool.setDiscardReason(reason);
    }

    @Override
    public IPage<AssetCapitalization> selectPage(Page<AssetCapitalization> page, AssetCapitalizationQuery query)
    {
        LambdaQueryWrapper<AssetCapitalization> wrapper = new LambdaQueryWrapper<AssetCapitalization>()
                .eq(AssetCapitalization::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID);
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getCapitalStatus()))
            {
                wrapper.eq(AssetCapitalization::getCapitalStatus, query.getCapitalStatus().trim());
            }
            if (StringUtils.isNotEmpty(query.getReceiptNo()))
            {
                wrapper.like(AssetCapitalization::getReceiptNo, query.getReceiptNo().trim());
            }
            if (StringUtils.isNotEmpty(query.getMaterialCode()))
            {
                wrapper.like(AssetCapitalization::getMaterialCode, query.getMaterialCode().trim());
            }
            if (StringUtils.isNotEmpty(query.getMaterialName()))
            {
                wrapper.like(AssetCapitalization::getMaterialName, query.getMaterialName().trim());
            }
            if (StringUtils.isNotEmpty(query.getSupplierName()))
            {
                wrapper.like(AssetCapitalization::getSupplierName, query.getSupplierName().trim());
            }
            if (StringUtils.isNotEmpty(query.getKeyword()))
            {
                String keyword = query.getKeyword().trim();
                wrapper.and(w -> w.like(AssetCapitalization::getReceiptNo, keyword)
                        .or().like(AssetCapitalization::getMaterialName, keyword)
                        .or().like(AssetCapitalization::getMaterialCode, keyword));
            }
            // 验收日期范围沿用 beginTime/endTime 键名（receipt_date 为 DATE，闭区间即可覆盖当天）
            Map<String, Object> params = query.getParams();
            if (params != null)
            {
                LocalDate begin = toLocalDateSafely(params.get("beginTime"));
                LocalDate end = toLocalDateSafely(params.get("endTime"));
                if (begin != null)
                {
                    wrapper.ge(AssetCapitalization::getReceiptDate, begin);
                }
                if (end != null)
                {
                    wrapper.le(AssetCapitalization::getReceiptDate, end);
                }
            }
        }
        wrapper.orderByDesc(AssetCapitalization::getGmtCreate).orderByDesc(AssetCapitalization::getId);
        return capitalizationMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetCapitalizationVO selectDetail(Long id)
    {
        AssetCapitalization pool = capitalizationMapper.selectById(id);
        if (pool == null)
        {
            throw new ServiceException("待转固记录不存在：" + id);
        }
        AssetCapitalizationVO vo = new AssetCapitalizationVO();
        vo.setPool(pool);
        BigDecimal capitalized = pool.getCapitalizedQty() == null ? BigDecimal.ZERO : pool.getCapitalizedQty();
        vo.setRemainQty(pool.getQualifiedQty().subtract(capitalized));
        return vo;
    }

    private static LocalDate toLocalDateSafely(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof LocalDate)
        {
            return (LocalDate) value;
        }
        Date date = value instanceof Date ? (Date) value : DateUtils.parseDate(value);
        return date == null ? null : date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }
}
