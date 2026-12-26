package com.bory.eam.mold.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.port.SiteRefQueryPort.SiteRef;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.MoldComponent;
import com.bory.eam.mold.domain.MoldFile;
import com.bory.eam.mold.domain.MoldLifeRecord;
import com.bory.eam.mold.domain.MoldLocationLog;
import com.bory.eam.mold.domain.MoldProduct;
import com.bory.eam.mold.domain.MoldStatusLog;
import com.bory.eam.mold.domain.MoldTypeConfig;
import com.bory.eam.mold.domain.dto.MoldAvailableQuery;
import com.bory.eam.mold.domain.dto.MoldOwnershipDTO;
import com.bory.eam.mold.domain.dto.MoldQuery;
import com.bory.eam.mold.domain.dto.MoldSaveDTO;
import com.bory.eam.mold.domain.dto.MoldScrapDTO;
import com.bory.eam.mold.domain.dto.MoldSiteChangeDTO;
import com.bory.eam.mold.domain.vo.MoldDetailVO;
import com.bory.eam.mold.enums.MoldStatusEnum;
import com.bory.eam.mold.mapper.MoldComponentMapper;
import com.bory.eam.mold.mapper.MoldFileMapper;
import com.bory.eam.mold.mapper.MoldLifeRecordMapper;
import com.bory.eam.mold.mapper.MoldLocationLogMapper;
import com.bory.eam.mold.mapper.MoldMapper;
import com.bory.eam.mold.mapper.MoldProductMapper;
import com.bory.eam.mold.mapper.MoldStatusLogMapper;
import com.bory.eam.mold.service.IMoldService;
import com.bory.eam.mold.service.IMoldStateService;
import com.bory.eam.mold.service.IMoldTypeConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模具主档服务实现（design §4.2.1 / §7.1）
 * <p>
 * 建档：类型与寿命白名单校验、warning_life 推算、站地点全路径快照、编号预检，
 * 同事务写 INIT:&lt;id&gt; 寿命台账。编辑：编号不可变，所有权/位置走专用操作，
 * 寿命方式与设计寿命仅在 DRAFT 且无消耗时允许修改，稀疏更新不覆盖状态与寿命并发敏感列。
 * 删除：仅 DRAFT/SCRAPPED 且无 USING，同事务清理无软删列的子表。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldServiceImpl implements IMoldService
{
    private static final Logger log = LoggerFactory.getLogger(MoldServiceImpl.class);

    /** 公司自有 */
    private static final String OWNERSHIP_COMPANY = "COMPANY";

    /** 字典 erp_mold_ownership 的全部取值 */
    private static final Set<String> ALLOWED_OWNERSHIPS = Set.of("COMPANY", "CUSTOMER", "SUPPLIER", "LEASED");

    /** 所有方类型：字典只允许供应商/客户（租赁模具也归到两者的出租方） */
    private static final Set<String> ALLOWED_OWNER_PARTY_TYPES = Set.of("SUPPLIER", "CUSTOMER");

    /** 字典 erp_mold_life_method 的全部取值 */
    private static final Set<String> ALLOWED_LIFE_METHODS = Set.of("COUNTER", "OUTPUT_QTY");

    /** 寿命单位缺省值（类型配置 life_unit 为空时兜底） */
    private static final String DEFAULT_LIFE_UNIT = "次";

    /** 预警等级：无预警 */
    private static final String WARNING_LEVEL_NONE = "NONE";

    /** 可上模的模具状态 */
    private static final String STATUS_AVAILABLE = "AVAILABLE";

    /** 类型配置未维护 warning_rate 时的兜底比例（与种子 70% 一致） */
    private static final BigDecimal DEFAULT_WARNING_RATE = BigDecimal.valueOf(70);

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** 详情日志 tab 各取最近 20 条 */
    private static final int LOG_LIMIT = 20;

    @Autowired
    private MoldMapper moldMapper;

    @Autowired
    private MoldLifeRecordMapper moldLifeRecordMapper;

    @Autowired
    private MoldStatusLogMapper moldStatusLogMapper;

    @Autowired
    private MoldLocationLogMapper moldLocationLogMapper;

    @Autowired
    private MoldProductMapper moldProductMapper;

    @Autowired
    private MoldComponentMapper moldComponentMapper;

    @Autowired
    private MoldFileMapper moldFileMapper;

    @Autowired
    private IMoldTypeConfigService moldTypeConfigService;

    @Autowired
    private MoldSiteSupport moldSiteSupport;

    @Autowired
    private IMoldStateService moldStateService;

    @Override
    public IPage<Mold> selectMoldPage(Page<Mold> page, MoldQuery query)
    {
        LambdaQueryWrapper<Mold> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getMoldCode()))
            {
                wrapper.like(Mold::getMoldCode, query.getMoldCode().trim());
            }
            if (StringUtils.isNotEmpty(query.getMoldName()))
            {
                wrapper.like(Mold::getMoldName, query.getMoldName().trim());
            }
            if (StringUtils.isNotEmpty(query.getTypeCode()))
            {
                wrapper.eq(Mold::getTypeCode, query.getTypeCode().trim());
            }
            if (StringUtils.isNotEmpty(query.getStatus()))
            {
                wrapper.eq(Mold::getStatus, query.getStatus().trim());
            }
            if (StringUtils.isNotEmpty(query.getOwnershipType()))
            {
                wrapper.eq(Mold::getOwnershipType, query.getOwnershipType().trim());
            }
            if (StringUtils.isNotEmpty(query.getLifeWarningLevel()))
            {
                wrapper.eq(Mold::getLifeWarningLevel, query.getLifeWarningLevel().trim());
            }
            if (StringUtils.isNotEmpty(query.getKeyword()))
            {
                String keyword = query.getKeyword().trim();
                wrapper.and(w -> w.like(Mold::getMoldCode, keyword)
                        .or().like(Mold::getMoldName, keyword));
            }
        }
        wrapper.orderByDesc(Mold::getGmtCreate).orderByDesc(Mold::getId);
        return moldMapper.selectPage(page, wrapper);
    }

    @Override
    public MoldDetailVO selectMoldDetail(Long id)
    {
        Mold mold = requireMold(id);
        MoldDetailVO vo = new MoldDetailVO();
        vo.setMold(mold);
        vo.setLifeRecords(moldLifeRecordMapper.selectList(new LambdaQueryWrapper<MoldLifeRecord>()
                .eq(MoldLifeRecord::getMoldId, id)
                .orderByDesc(MoldLifeRecord::getCreateTime)
                .orderByDesc(MoldLifeRecord::getId)
                .last("LIMIT " + LOG_LIMIT)));
        vo.setStatusLogs(moldStatusLogMapper.selectList(new LambdaQueryWrapper<MoldStatusLog>()
                .eq(MoldStatusLog::getMoldId, id)
                .orderByDesc(MoldStatusLog::getCreateTime)
                .orderByDesc(MoldStatusLog::getId)
                .last("LIMIT " + LOG_LIMIT)));
        vo.setLocationLogs(moldLocationLogMapper.selectList(new LambdaQueryWrapper<MoldLocationLog>()
                .eq(MoldLocationLog::getMoldId, id)
                .orderByDesc(MoldLocationLog::getCreateTime)
                .orderByDesc(MoldLocationLog::getId)
                .last("LIMIT " + LOG_LIMIT)));
        // 适用产品/组件/附件（004）：一次性带出，前端详情抽屉直接渲染
        vo.setProducts(moldProductMapper.selectList(new LambdaQueryWrapper<MoldProduct>()
                .eq(MoldProduct::getMoldId, id)
                .orderByDesc(MoldProduct::getIsDefault)
                .orderByDesc(MoldProduct::getId)));
        vo.setComponents(moldComponentMapper.selectList(new LambdaQueryWrapper<MoldComponent>()
                .eq(MoldComponent::getMoldId, id)
                .orderByAsc(MoldComponent::getComponentCode)
                .orderByAsc(MoldComponent::getId)));
        vo.setFiles(moldFileMapper.selectList(new LambdaQueryWrapper<MoldFile>()
                .eq(MoldFile::getMoldId, id)
                .orderByDesc(MoldFile::getCreateTime)
                .orderByDesc(MoldFile::getId)));
        return vo;
    }

    @Override
    public Mold selectMoldById(Long id)
    {
        return id == null ? null : moldMapper.selectById(id);
    }

    @Override
    public List<Mold> selectAvailableMolds(MoldAvailableQuery query)
    {
        LambdaQueryWrapper<Mold> wrapper = new LambdaQueryWrapper<Mold>()
                .eq(Mold::getEnabled, 1)
                .eq(Mold::getStatus, STATUS_AVAILABLE)
                // 已有进行中上模记录的模具不可再上模（应用层预检，uk_mold_active 兜底）
                .notExists("SELECT 1 FROM mold_usage WHERE mold_id = mold.id "
                        + "AND status = 'USING' AND del_flag = '0'");
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getTypeCode()))
            {
                wrapper.eq(Mold::getTypeCode, query.getTypeCode().trim());
            }
            if (StringUtils.isNotEmpty(query.getKeyword()))
            {
                String keyword = query.getKeyword().trim();
                wrapper.and(w -> w.like(Mold::getMoldCode, keyword)
                        .or().like(Mold::getMoldName, keyword));
            }
        }
        wrapper.orderByAsc(Mold::getMoldCode).orderByAsc(Mold::getId);
        List<Mold> candidates = moldMapper.selectList(wrapper);
        if (query == null || (query.getMaterialId() == null && query.getBomId() == null))
        {
            return candidates;
        }
        return filterByApplicableProduct(candidates, query);
    }

    /**
     * 适用产品过滤，口径与上模（MoldUsageServiceImpl）一致：
     * 未配置启用适用产品的模具放行；有配置时须命中且当天在 [生效日, 失效日] 内。
     */
    private List<Mold> filterByApplicableProduct(List<Mold> candidates, MoldAvailableQuery query)
    {
        if (candidates.isEmpty())
        {
            return candidates;
        }
        List<Long> moldIds = candidates.stream().map(Mold::getId).toList();
        List<MoldProduct> configs = moldProductMapper.selectList(new LambdaQueryWrapper<MoldProduct>()
                .in(MoldProduct::getMoldId, moldIds)
                .eq(MoldProduct::getEnabled, 1));
        Map<Long, List<MoldProduct>> configMap = (configs == null ? List.<MoldProduct>of() : configs)
                .stream()
                .collect(Collectors.groupingBy(MoldProduct::getMoldId));
        LocalDate today = LocalDate.now();
        return candidates.stream()
                .filter(mold -> {
                    List<MoldProduct> own = configMap.get(mold.getId());
                    if (own == null || own.isEmpty())
                    {
                        return true;
                    }
                    return own.stream().anyMatch(config -> matchesProduct(config, query) && inEffect(config, today));
                })
                .toList();
    }

    /** 查询条件里给出的物料/BOM 必须与配置一致（未给出的维度不参与比较） */
    private static boolean matchesProduct(MoldProduct config, MoldAvailableQuery query)
    {
        if (query.getMaterialId() != null && !Objects.equals(config.getMaterialId(), query.getMaterialId()))
        {
            return false;
        }
        if (query.getBomId() != null && !Objects.equals(config.getBomId(), query.getBomId()))
        {
            return false;
        }
        return true;
    }

    /** 当天是否落在 [effective_date, expiry_date]，空表示该端不限 */
    private static boolean inEffect(MoldProduct config, LocalDate today)
    {
        boolean afterStart = config.getEffectiveDate() == null
                || !today.isBefore(config.getEffectiveDate());
        boolean beforeEnd = config.getExpiryDate() == null
                || !today.isAfter(config.getExpiryDate());
        return afterStart && beforeEnd;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertMold(MoldSaveDTO dto, String operator)
    {
        if (dto.getDesignLife() == null || dto.getDesignLife().signum() <= 0)
        {
            // Controller 的 @DecimalMin 已拦住常规请求，这里兜住批量导入等直接调用
            throw new ServiceException("设计寿命必须大于0");
        }
        validateOwnership(dto.getOwnershipType(), dto.getOwnerPartyType(), dto.getOwnerPartyId(),
                dto.getAssetId());
        MoldTypeConfig typeConfig = requireEnabledType(dto.getTypeCode());
        String lifeMethod = resolveLifeMethod(dto.getLifeMethod(), typeConfig);
        String lifeUnit = resolveLifeUnit(dto.getLifeUnit(), typeConfig, null);
        BigDecimal designLife = dto.getDesignLife();
        BigDecimal warningLife = resolveWarningLife(dto.getWarningLife(), designLife, typeConfig);

        String moldCode = dto.getMoldCode().trim();
        if (moldMapper.countByActiveMoldCode(moldCode) > 0)
        {
            throw new ServiceException("模具编号已存在：" + moldCode);
        }

        Mold mold = new Mold();
        mold.setMoldCode(moldCode);
        mold.setMoldName(dto.getMoldName().trim());
        mold.setTypeCode(dto.getTypeCode().trim());
        mold.setMoldCategory(dto.getMoldCategory());
        mold.setSpecification(dto.getSpecification());
        mold.setMoldModel(dto.getMoldModel());
        mold.setDrawingNo(dto.getDrawingNo());
        mold.setOwnershipType(dto.getOwnershipType().trim());
        mold.setOwnerPartyType(dto.getOwnerPartyType());
        mold.setOwnerPartyId(dto.getOwnerPartyId());
        mold.setOwnerPartyName(dto.getOwnerPartyName());
        mold.setLeaseStartDate(dto.getLeaseStartDate());
        mold.setLeaseEndDate(dto.getLeaseEndDate());
        mold.setContractNo(dto.getContractNo());
        mold.setAssetId(dto.getAssetId());
        mold.setSupplierId(dto.getSupplierId());
        mold.setManufacturer(dto.getManufacturer());
        mold.setPurchaseDate(dto.getPurchaseDate());
        mold.setLifeMethod(lifeMethod);
        mold.setLifeUnit(lifeUnit);
        mold.setDesignLife(designLife);
        mold.setWarningLife(warningLife);
        mold.setCurrentLife(BigDecimal.ZERO);
        mold.setRemainingLife(designLife);
        mold.setLifeRate(BigDecimal.ZERO);
        mold.setLifeReleaseQty(BigDecimal.ZERO);
        mold.setLifeWarningLevel(WARNING_LEVEL_NONE);
        mold.setCavityCount(dto.getCavityCount() == null ? 1 : dto.getCavityCount());
        mold.setStatus(MoldStatusEnum.DRAFT.name());
        mold.setEnabled(1);
        if (dto.getSiteId() != null)
        {
            SiteRef site = moldSiteSupport.requireEnabledSite(dto.getSiteId());
            mold.setSiteId(site.getId());
            mold.setSiteName(moldSiteSupport.buildFullPathName(site));
        }
        mold.setStoragePosition(dto.getStoragePosition());
        mold.setWeight(dto.getWeight());
        mold.setWeightUnit(dto.getWeightUnit());
        mold.setRemark(dto.getRemark());
        mold.setCreateBy(operator);
        mold.setUpdateBy(operator);
        try
        {
            moldMapper.insert(mold);
        }
        catch (DuplicateKeyException e)
        {
            // 预检与 insert 之间有并发窗口：兜住 uk_mold_code_active 冲突，不泄露 SQL 原文
            throw new ServiceException("模具编号已存在：" + moldCode);
        }

        writeInitialLifeRecord(mold, operator);
        return mold.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMold(MoldSaveDTO dto, String operator)
    {
        if (dto.getId() == null)
        {
            throw new ServiceException("模具ID不能为空");
        }
        Mold existing = requireMoldForUpdate(dto.getId());
        String moldCode = dto.getMoldCode().trim();
        if (!Objects.equals(existing.getMoldCode(), moldCode))
        {
            throw new ServiceException("模具编号不允许修改");
        }
        validateOwnership(dto.getOwnershipType(), dto.getOwnerPartyType(), dto.getOwnerPartyId(),
                dto.getAssetId());
        // 所有权与位置是受保护操作（§10.2），必须走专用接口留痕
        if (ownershipChanged(existing, dto))
        {
            throw new ServiceException("所有权/固定资产关联请通过「所有权变更」操作调整");
        }
        if (dto.getSiteId() != null && !Objects.equals(dto.getSiteId(), existing.getSiteId()))
        {
            throw new ServiceException("存放地点请通过「位置移动」操作调整");
        }

        String typeCode = dto.getTypeCode().trim();
        MoldTypeConfig typeConfig = requireEnabledType(typeCode);
        List<String> allowedMethods = splitLifeMethods(typeConfig.getAllowedLifeMethods());
        String lifeMethod = StringUtils.isNotEmpty(dto.getLifeMethod())
                ? resolveLifeMethod(dto.getLifeMethod(), typeConfig)
                : existing.getLifeMethod();
        if (!allowedMethods.contains(lifeMethod))
        {
            throw new ServiceException("模具类型「" + typeConfig.getTypeName()
                    + "」不支持当前寿命方式：" + lifeMethod + "，可选 " + allowedMethods);
        }

        boolean lifeConfigLocked = !MoldStatusEnum.DRAFT.name().equals(existing.getStatus())
                || positive(existing.getCurrentLife());
        if (lifeConfigLocked && (!Objects.equals(existing.getLifeMethod(), lifeMethod)
                || decimalChanged(dto.getDesignLife(), existing.getDesignLife())))
        {
            throw new ServiceException("仅草稿且无寿命消耗的模具允许修改寿命方式与设计寿命");
        }

        BigDecimal designLife = dto.getDesignLife();
        BigDecimal warningLife = dto.getWarningLife() != null
                ? dto.getWarningLife()
                : (decimalChanged(designLife, existing.getDesignLife())
                        ? computeWarningLife(designLife, typeConfig)
                        : existing.getWarningLife());
        String lifeUnit = resolveLifeUnit(dto.getLifeUnit(), typeConfig,
                Objects.equals(existing.getLifeMethod(), lifeMethod) ? existing.getLifeUnit() : null);

        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, existing.getId())
                .set(Mold::getMoldName, dto.getMoldName().trim())
                .set(Mold::getTypeCode, typeCode)
                .set(Mold::getMoldCategory, dto.getMoldCategory())
                .set(Mold::getSpecification, dto.getSpecification())
                .set(Mold::getMoldModel, dto.getMoldModel())
                .set(Mold::getDrawingNo, dto.getDrawingNo())
                .set(Mold::getLeaseStartDate, dto.getLeaseStartDate())
                .set(Mold::getLeaseEndDate, dto.getLeaseEndDate())
                .set(Mold::getContractNo, dto.getContractNo())
                .set(Mold::getSupplierId, dto.getSupplierId())
                .set(Mold::getManufacturer, dto.getManufacturer())
                .set(Mold::getPurchaseDate, dto.getPurchaseDate())
                .set(Mold::getCavityCount, dto.getCavityCount() == null
                        ? existing.getCavityCount() : dto.getCavityCount())
                .set(Mold::getStoragePosition, dto.getStoragePosition())
                .set(Mold::getWeight, dto.getWeight())
                .set(Mold::getWeightUnit, dto.getWeightUnit())
                .set(Mold::getRemark, dto.getRemark())
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        if (!lifeConfigLocked)
        {
            // 草稿且从未消耗：设计寿命可变，剩余寿命与比例在同一条更新里归一到新基线
            update.set(Mold::getLifeMethod, lifeMethod)
                    .set(Mold::getLifeUnit, lifeUnit)
                    .set(Mold::getDesignLife, designLife)
                    .set(Mold::getWarningLife, warningLife)
                    .set(Mold::getRemainingLife, designLife)
                    .set(Mold::getLifeRate, BigDecimal.ZERO);
        }
        if (moldMapper.update(null, update) <= 0)
        {
            throw new ServiceException("模具不存在或已删除：" + dto.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMold(Long id)
    {
        Mold existing = requireMoldForUpdate(id);
        boolean deletable = MoldStatusEnum.DRAFT.name().equals(existing.getStatus())
                || MoldStatusEnum.SCRAPPED.name().equals(existing.getStatus());
        if (!deletable)
        {
            throw new ServiceException("仅草稿或已报废的模具允许删除，当前状态："
                    + MoldStatusEnum.labelOf(existing.getStatus()));
        }
        if (moldMapper.countActiveUsage(id) > 0)
        {
            throw new ServiceException("模具存在使用中的记录，不允许删除");
        }
        // 子表无软删列（design §4.1）：随主档同事务物理清理；台账/日志保留历史
        moldProductMapper.deleteByMoldId(id);
        moldComponentMapper.deleteByMoldId(id);
        moldFileMapper.deleteByMoldId(id);
        moldMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeEnabled(Long id, Integer enabled, String operator)
    {
        if (enabled == null || (enabled != 0 && enabled != 1))
        {
            throw new ServiceException("启用状态只能为 0 或 1");
        }
        Mold existing = requireMoldForUpdate(id);
        if (MoldStatusEnum.SCRAPPED.name().equals(existing.getStatus()) && enabled == 1)
        {
            throw new ServiceException("已报废模具不允许重新启用");
        }
        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, id)
                .set(Mold::getEnabled, enabled)
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        if (moldMapper.update(null, update) <= 0)
        {
            throw new ServiceException("模具不存在或已删除：" + id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitAcceptance(Long id, String operator)
    {
        Mold existing = requireMoldForUpdate(id);
        if (!MoldStatusEnum.DRAFT.name().equals(existing.getStatus()))
        {
            throw new ServiceException("仅草稿状态的模具允许提交验收，当前状态："
                    + MoldStatusEnum.labelOf(existing.getStatus()));
        }
        validateAcceptanceReady(existing);
        moldStateService.changeStatus(id, MoldStatusEnum.PENDING_ACCEPTANCE.name(), "MANUAL", null,
                "提交验收", operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acceptMold(Long id, String operator)
    {
        Mold existing = requireMoldForUpdate(id);
        if (!MoldStatusEnum.PENDING_ACCEPTANCE.name().equals(existing.getStatus()))
        {
            throw new ServiceException("仅待验收状态的模具允许验收，当前状态："
                    + MoldStatusEnum.labelOf(existing.getStatus()));
        }
        if (existing.getAcceptanceDate() == null)
        {
            LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                    .eq(Mold::getId, id)
                    .set(Mold::getAcceptanceDate, LocalDate.now())
                    .set(Mold::getUpdateBy, operator)
                    .set(Mold::getGmtModified, new Date());
            moldMapper.update(null, update);
        }
        moldStateService.changeStatus(id, MoldStatusEnum.AVAILABLE.name(), "MANUAL", null,
                "验收通过", operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeOwnership(Long id, MoldOwnershipDTO dto, String operator)
    {
        Mold existing = requireMoldForUpdate(id);
        String ownershipType = dto.getOwnershipType().trim();
        validateOwnership(ownershipType, dto.getOwnerPartyType(), dto.getOwnerPartyId(),
                dto.getAssetId());

        // 离开 COMPANY 时强制清空固定资产与所有方；回到 COMPANY 时清空所有方
        boolean company = OWNERSHIP_COMPANY.equals(ownershipType);
        String ownerPartyType = company ? null : dto.getOwnerPartyType().trim();
        Long ownerPartyId = company ? null : dto.getOwnerPartyId();
        String ownerPartyName = company ? null : dto.getOwnerPartyName();
        Long assetId = company ? dto.getAssetId() : null;

        if (Objects.equals(existing.getOwnershipType(), ownershipType)
                && Objects.equals(existing.getOwnerPartyType(), ownerPartyType)
                && Objects.equals(existing.getOwnerPartyId(), ownerPartyId)
                && Objects.equals(existing.getOwnerPartyName(), ownerPartyName)
                && Objects.equals(existing.getAssetId(), assetId))
        {
            // 所有权与所有方均未变化：幂等返回，不写审计日志
            return;
        }

        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, id)
                .set(Mold::getOwnershipType, ownershipType)
                .set(Mold::getOwnerPartyType, ownerPartyType)
                .set(Mold::getOwnerPartyId, ownerPartyId)
                .set(Mold::getOwnerPartyName, ownerPartyName)
                .set(Mold::getAssetId, assetId)
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        if (moldMapper.update(null, update) <= 0)
        {
            throw new ServiceException("模具不存在或已删除：" + id);
        }

        writeOwnershipLog(existing, ownershipType, ownerPartyType, ownerPartyId,
                ownerPartyName, dto.getChangeReason(), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeSite(Long id, MoldSiteChangeDTO dto, String operator)
    {
        Mold existing = requireMoldForUpdate(id);
        SiteRef site = moldSiteSupport.requireEnabledSite(dto.getSiteId());
        if (Objects.equals(existing.getSiteId(), site.getId()))
        {
            // 目标地点与当前一致：幂等返回，不写位置日志
            return;
        }
        String fullPathName = moldSiteSupport.buildFullPathName(site);

        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, id)
                .set(Mold::getSiteId, site.getId())
                .set(Mold::getSiteName, fullPathName)
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        if (moldMapper.update(null, update) <= 0)
        {
            throw new ServiceException("模具不存在或已删除：" + id);
        }

        MoldLocationLog log = new MoldLocationLog();
        log.setMoldId(id);
        log.setBeforeSiteId(existing.getSiteId());
        log.setBeforeSiteName(existing.getSiteName());
        log.setAfterSiteId(site.getId());
        log.setAfterSiteName(fullPathName);
        log.setChangeReason(dto.getChangeReason().trim());
        log.setSourceType("MANUAL");
        log.setOperatorId(currentUserIdQuietly());
        log.setCreateBy(operator);
        log.setCreateTime(new Date());
        moldLocationLogMapper.insert(log);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void scrapMold(Long id, MoldScrapDTO dto, String operator)
    {
        Mold existing = requireMoldForUpdate(id);
        if (MoldStatusEnum.SCRAPPED.name().equals(existing.getStatus()))
        {
            // 已报废：幂等返回，不重复写日志
            return;
        }
        if (MoldStatusEnum.IN_USE.name().equals(existing.getStatus()))
        {
            throw new ServiceException("模具正在使用中，请先下模后再报废");
        }
        if (moldMapper.countActiveUsage(id) > 0)
        {
            throw new ServiceException("模具存在使用中的记录，不允许报废");
        }

        String reason = dto.getChangeReason().trim();
        moldStateService.changeStatus(id, MoldStatusEnum.SCRAPPED.name(), "MANUAL", null,
                "报废：" + reason, operator);
        // 报废后对下游不可见（design §5.5）：与状态变更同一事务置 enabled=0
        LambdaUpdateWrapper<Mold> update = new LambdaUpdateWrapper<Mold>()
                .eq(Mold::getId, id)
                .set(Mold::getEnabled, 0)
                .set(Mold::getUpdateBy, operator)
                .set(Mold::getGmtModified, new Date());
        moldMapper.update(null, update);
    }

    /**
     * 所有权变更留痕（design §5.5）：状态不变，before/after 写当前状态，
     * change_reason 记录旧→新与变更原因，source_type=MANUAL。
     */
    private void writeOwnershipLog(Mold existing, String ownershipType, String ownerPartyType,
            Long ownerPartyId, String ownerPartyName, String changeReason, String operator)
    {
        StringBuilder reason = new StringBuilder("所有权变更：")
                .append(existing.getOwnershipType()).append(" → ").append(ownershipType);
        if (!OWNERSHIP_COMPANY.equals(ownershipType))
        {
            reason.append("（所有方：").append(ownerPartyType).append(' ').append(ownerPartyId);
            if (StringUtils.isNotEmpty(ownerPartyName))
            {
                reason.append(' ').append(ownerPartyName);
            }
            reason.append('）');
        }
        reason.append("；原因：").append(changeReason.trim());

        MoldStatusLog log = new MoldStatusLog();
        log.setMoldId(existing.getId());
        log.setBeforeStatus(existing.getStatus());
        log.setAfterStatus(existing.getStatus());
        log.setSourceType("MANUAL");
        log.setChangeReason(reason.toString());
        log.setOperatorId(currentUserIdQuietly());
        log.setCreateBy(operator);
        log.setCreateTime(new Date());
        moldStatusLogMapper.insert(log);
    }

    /**
     * 建档初始化台账：idem_key=INIT:&lt;moldId&gt;，记录寿命基线 0（current_life 的起点），
     * change_type=INITIAL。uk_life_idem 保证同一模具只可能有一条。
     */
    private void writeInitialLifeRecord(Mold mold, String operator)
    {
        MoldLifeRecord record = new MoldLifeRecord();
        record.setMoldId(mold.getId());
        record.setIdemKey("INIT:" + mold.getId());
        record.setChangeType("INITIAL");
        record.setSourceType("MANUAL");
        record.setSourceRef(mold.getMoldCode());
        record.setChangeQty(BigDecimal.ZERO);
        record.setBeforeLife(BigDecimal.ZERO);
        record.setAfterLife(BigDecimal.ZERO);
        record.setLifeMethod(mold.getLifeMethod());
        record.setReason("建档初始化寿命基线");
        record.setOperatorId(currentUserIdQuietly());
        record.setCreateBy(operator);
        record.setCreateTime(new Date());
        moldLifeRecordMapper.insert(record);
    }

    /** 所有权校验（design §4.2.1）：非 COMPANY 不得挂固定资产，且必须填所有方 */
    private void validateOwnership(String ownershipType, String ownerPartyType, Long ownerPartyId, Long assetId)
    {
        if (StringUtils.isEmpty(ownershipType) || !ALLOWED_OWNERSHIPS.contains(ownershipType.trim()))
        {
            throw new ServiceException("所有权不合法：" + ownershipType);
        }
        if (OWNERSHIP_COMPANY.equals(ownershipType.trim()))
        {
            return;
        }
        if (assetId != null)
        {
            throw new ServiceException("客户/供应商/租赁模具不允许关联固定资产");
        }
        if (StringUtils.isEmpty(ownerPartyType) || ownerPartyId == null)
        {
            throw new ServiceException("非公司所有权的模具必须填写所有方类型与所有方");
        }
        if (!ALLOWED_OWNER_PARTY_TYPES.contains(ownerPartyType.trim()))
        {
            throw new ServiceException("所有方类型只能为 SUPPLIER 或 CUSTOMER");
        }
    }

    /** 类型必须存在且启用（停用类型不允许再建档/改档） */
    private MoldTypeConfig requireEnabledType(String typeCode)
    {
        String code = typeCode == null ? null : typeCode.trim();
        MoldTypeConfig matched = null;
        for (MoldTypeConfig config : moldTypeConfigService.selectTypeList())
        {
            if (Objects.equals(code, config.getTypeCode()))
            {
                matched = config;
                break;
            }
        }
        if (matched == null)
        {
            throw new ServiceException("模具类型不存在：" + code);
        }
        if (matched.getEnabled() == null || matched.getEnabled() != 1)
        {
            throw new ServiceException("模具类型已停用：" + matched.getTypeName());
        }
        return matched;
    }

    /** 寿命方式：空取类型默认，非空必须在类型的 allowed_life_methods 内 */
    private String resolveLifeMethod(String requested, MoldTypeConfig typeConfig)
    {
        List<String> allowed = splitLifeMethods(typeConfig.getAllowedLifeMethods());
        String method = StringUtils.isNotEmpty(requested) ? requested.trim() : typeConfig.getLifeMethod();
        if (StringUtils.isEmpty(method))
        {
            throw new ServiceException("模具类型未配置默认寿命方式：" + typeConfig.getTypeCode());
        }
        if (!ALLOWED_LIFE_METHODS.contains(method))
        {
            throw new ServiceException("寿命方式不合法：" + method);
        }
        if (!allowed.contains(method))
        {
            throw new ServiceException("模具类型「" + typeConfig.getTypeName()
                    + "」不允许寿命方式：" + method + "，可选 " + allowed);
        }
        return method;
    }

    /** 寿命单位：请求值 > 已保留值 > 类型默认 > 「次」 */
    private String resolveLifeUnit(String requested, MoldTypeConfig typeConfig, String existingUnit)
    {
        if (StringUtils.isNotEmpty(requested))
        {
            return requested.trim();
        }
        if (StringUtils.isNotEmpty(existingUnit))
        {
            return existingUnit;
        }
        return StringUtils.isNotEmpty(typeConfig.getLifeUnit()) ? typeConfig.getLifeUnit() : DEFAULT_LIFE_UNIT;
    }

    /** warning_life 为空时按类型 warning_rate 推算（design §4.2.1） */
    private BigDecimal resolveWarningLife(BigDecimal requested, BigDecimal designLife, MoldTypeConfig typeConfig)
    {
        return requested != null ? requested : computeWarningLife(designLife, typeConfig);
    }

    private BigDecimal computeWarningLife(BigDecimal designLife, MoldTypeConfig typeConfig)
    {
        BigDecimal rate = typeConfig.getWarningRate() == null
                ? DEFAULT_WARNING_RATE : typeConfig.getWarningRate();
        return designLife.multiply(rate).divide(HUNDRED, 3, RoundingMode.HALF_UP);
    }

    /** 逗号串拆数组，与类型配置服务同口径（忽略空项与重复项） */
    private static List<String> splitLifeMethods(String raw)
    {
        List<String> methods = new java.util.ArrayList<>();
        if (!StringUtils.hasText(raw))
        {
            return methods;
        }
        for (String part : raw.split(","))
        {
            String method = part.trim();
            if (!method.isEmpty() && !methods.contains(method))
            {
                methods.add(method);
            }
        }
        return methods;
    }

    /** 所有权/固定资产关联是否被请求修改（null 视为本次不修改） */
    private static boolean ownershipChanged(Mold existing, MoldSaveDTO dto)
    {
        return changed(dto.getOwnershipType(), existing.getOwnershipType())
                || changed(dto.getOwnerPartyType(), existing.getOwnerPartyType())
                || changed(dto.getOwnerPartyId(), existing.getOwnerPartyId())
                || changed(dto.getAssetId(), existing.getAssetId());
    }

    /** 提交验收前置：类型/寿命/所有权齐全（design §4.3） */
    private void validateAcceptanceReady(Mold mold)
    {
        if (StringUtils.isEmpty(mold.getTypeCode()))
        {
            throw new ServiceException("模具类型未填写，不能提交验收");
        }
        if (StringUtils.isEmpty(mold.getLifeMethod()))
        {
            throw new ServiceException("寿命方式未填写，不能提交验收");
        }
        if (mold.getDesignLife() == null || mold.getDesignLife().signum() <= 0)
        {
            throw new ServiceException("设计寿命必须大于0，不能提交验收");
        }
        if (StringUtils.isEmpty(mold.getOwnershipType()))
        {
            throw new ServiceException("所有权未填写，不能提交验收");
        }
        if (!OWNERSHIP_COMPANY.equals(mold.getOwnershipType())
                && (StringUtils.isEmpty(mold.getOwnerPartyType()) || mold.getOwnerPartyId() == null))
        {
            throw new ServiceException("非公司所有权的模具必须填写所有方，不能提交验收");
        }
    }

    private Mold requireMold(Long id)
    {
        Mold mold = id == null ? null : moldMapper.selectById(id);
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + id);
        }
        return mold;
    }

    /** 编辑/删除/状态动作前锁行；selectByIdForUpdate 已过滤 del_flag */
    private Mold requireMoldForUpdate(Long id)
    {
        Mold mold = id == null ? null : moldMapper.selectByIdForUpdate(id);
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + id);
        }
        return mold;
    }

    private static boolean positive(BigDecimal value)
    {
        return value != null && value.signum() > 0;
    }

    /** 请求值非空且与库内不一致才视为变更；null 表示本次不修改该字段 */
    private static boolean changed(Object dtoValue, Object existingValue)
    {
        return dtoValue != null && !Objects.equals(dtoValue, existingValue);
    }

    /** BigDecimal 按数值比较，避免请求体与库内 scale 不同（1000 vs 1000.000）被误判为变更 */
    private static boolean decimalChanged(BigDecimal dtoValue, BigDecimal existingValue)
    {
        return dtoValue != null && (existingValue == null || dtoValue.compareTo(existingValue) != 0);
    }

    /**
     * 寿命台账的操作人ID：系统/任务上下文取不到时留空，不影响主业务。
     */
    private static Long currentUserIdQuietly()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户ID失败，模具主档操作人ID按空值继续", e);
            return null;
        }
    }
}
