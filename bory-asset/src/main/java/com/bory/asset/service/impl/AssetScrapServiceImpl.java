package com.bory.asset.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetConstants;
import com.bory.asset.domain.AssetChangeRecord;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.AssetScrapRecord;
import com.bory.asset.domain.dto.AssetScrapDTO;
import com.bory.asset.mapper.AssetChangeRecordMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.mapper.AssetScrapRecordMapper;
import com.bory.asset.service.IAssetScrapService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import com.bory.site.domain.Site;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产报废服务实现
 * <p>
 * 口径（design §4.7）：锁资产 → 已 SCRAPPED 拒绝 → 未完结维修单拒绝
 * → 处置地点用途校验与全路径快照（须 WAREHOUSE，早于发号）→ 写报废单
 * （单号发号、净值快照、审批状态 APPROVED）→ 资产置 SCRAPPED 终态。
 * 传处置地点且与当前地点不同时，额外记一笔 RETURN 变更台账并把 site 迁至处置区；
 * 报废不走库存，不生成 inv_transfer / inv_receipt。
 * 终态后变更/点检/报修/折旧均由各自服务校验状态拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class AssetScrapServiceImpl implements IAssetScrapService
{
    private static final Logger log = LoggerFactory.getLogger(AssetScrapServiceImpl.class);

    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** 逻辑删除标记（库内删除值） */
    private static final String DEL_FLAG_DELETED = "2";

    private static final String REPAIR_PENDING = "PENDING";
    private static final String REPAIR_IN_PROGRESS = "REPAIRING";

    private static final String APPROVAL_APPROVED = "APPROVED";

    private static final String RULE_CODE_SCRAP = "ASSET_SCRAP";

    private static final String RULE_CODE_CHANGE = "ASSET_CHANGE";

    /** 变更类型：退库/迁出（报废处置移库台账） */
    private static final String CHANGE_RETURN = "RETURN";

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetRepairRecordMapper repairMapper;

    @Autowired
    private AssetScrapRecordMapper scrapMapper;

    @Autowired
    private AssetChangeRecordMapper changeRecordMapper;

    @Autowired
    private AssetSiteSupport siteSupport;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createScrap(AssetScrapDTO dto)
    {
        if (dto == null || dto.getAssetId() == null)
        {
            throw new ServiceException("资产不能为空");
        }
        // 入参校验前置：编码生成在 REQUIRES_NEW 独立事务中提交，主事务回滚不退号，非法入参不应耗号
        String reason = requireText(dto.getScrapReason(), "报废原因不能为空");
        if (dto.getSalvageIncome() != null && dto.getSalvageIncome().signum() < 0)
        {
            throw new ServiceException("残值收入不能为负数");
        }

        // 行锁：重复报废与未完结维修单守卫必须串行
        AssetInfo asset = assetInfoMapper.selectByIdForUpdate(dto.getAssetId());
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + dto.getAssetId());
        }
        if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
        {
            throw new ServiceException("资产已报废，不允许重复办理");
        }
        if (!openRepairs(asset.getId()).isEmpty())
        {
            throw new ServiceException("存在未完结维修单，请先完结或置为无法修复");
        }

        // 处置区只认仓库节点（design §4.12）；用途校验与全路径快照（超长会抛异常）
        // 一起前置到发号之前，避免非法入参耗掉报废单号
        Site disposalSite = dto.getDisposalSiteId() == null ? null
                : siteSupport.requireUsage(dto.getDisposalSiteId(), AssetSiteSupport.USAGE_WAREHOUSE);
        String disposalSiteName = disposalSite == null ? null : siteSupport.buildFullPathName(disposalSite);

        AssetScrapRecord record = new AssetScrapRecord();
        record.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        record.setScrapNo(businessCodeService.generate(RULE_CODE_SCRAP));
        record.setAssetId(asset.getId());
        record.setAssetCode(asset.getAssetCode());
        record.setAssetName(asset.getAssetName());
        record.setScrapDate(dto.getScrapDate() == null ? LocalDate.now(AssetConstants.BIZ_ZONE) : dto.getScrapDate());
        record.setScrapReason(reason);
        record.setNetValueAtScrap(asset.getNetValue() == null ? BigDecimal.ZERO : asset.getNetValue());
        record.setSalvageIncome(dto.getSalvageIncome() == null ? BigDecimal.ZERO : dto.getSalvageIncome());
        record.setApprovalStatus(APPROVAL_APPROVED);
        record.setDisposalSiteId(disposalSite == null ? null : disposalSite.getId());
        record.setDisposalSiteName(disposalSiteName);
        try
        {
            scrapMapper.insert(record);
        }
        catch (DuplicateKeyException e)
        {
            // 并发下由 uk_scrap_asset_id / uk_asset_scrap_no 兜底，日志保留原始冲突供排查
            log.warn("报废单落库冲突，scrapNo={}, assetId={}", record.getScrapNo(), asset.getId(), e);
            throw new ServiceException("报废单号冲突或资产已报废，请刷新后重试：" + record.getScrapNo());
        }

        // 实物迁库：只在处置地点与当前地点不同时记一笔 RETURN 台账；
        // 报废不走库存，不生成 inv_transfer / inv_receipt（design §2.6）
        boolean disposalMoved = disposalSite != null && !Objects.equals(disposalSite.getId(), asset.getSiteId());
        if (disposalMoved)
        {
            AssetChangeRecord change = new AssetChangeRecord();
            change.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
            change.setAssetId(asset.getId());
            change.setAssetCode(asset.getAssetCode());
            change.setAssetName(asset.getAssetName());
            change.setChangeType(CHANGE_RETURN);
            change.setChangeReason("报废处置移库：" + record.getScrapNo());
            change.setBeforeStatus(asset.getAssetStatus());
            change.setBeforeDeptId(asset.getDeptId());
            change.setBeforeDeptName(asset.getDeptName());
            change.setBeforeCustodianId(asset.getCustodianId());
            change.setBeforeCustodianName(asset.getCustodianName());
            change.setBeforeSiteId(asset.getSiteId());
            change.setBeforeSiteName(asset.getSiteName());
            // 报废不解除保管人与部门，after 快照只在状态与地点上变化
            change.setAfterStatus(STATUS_SCRAPPED);
            change.setAfterDeptId(asset.getDeptId());
            change.setAfterDeptName(asset.getDeptName());
            change.setAfterCustodianId(asset.getCustodianId());
            change.setAfterCustodianName(asset.getCustodianName());
            change.setAfterSiteId(disposalSite.getId());
            change.setAfterSiteName(record.getDisposalSiteName());
            change.setChangeNo(businessCodeService.generate(RULE_CODE_CHANGE));
            changeRecordMapper.insert(change);
        }

        // 终态：稀疏 update 只写状态与审计列（迁库时一并写地点快照），
        // 此后变更/点检/报修/折旧一律拒绝
        LambdaUpdateWrapper<AssetInfo> assetPatch = new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, asset.getId())
                .set(AssetInfo::getAssetStatus, STATUS_SCRAPPED);
        if (disposalMoved)
        {
            assetPatch.set(AssetInfo::getSiteId, disposalSite.getId())
                    .set(AssetInfo::getSiteName, record.getDisposalSiteName());
        }
        int rows = assetInfoMapper.update(null, assetPatch
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetInfo::getGmtModified, new Date()));
        if (rows <= 0)
        {
            throw new ServiceException("资产不存在或已删除：" + asset.getId());
        }
        asset.setAssetStatus(STATUS_SCRAPPED);
        if (disposalMoved)
        {
            asset.setSiteId(disposalSite.getId());
            asset.setSiteName(record.getDisposalSiteName());
        }
        return record.getId();
    }

    @Override
    public IPage<AssetScrapRecord> selectScrapPage(Page<AssetScrapRecord> page, AssetScrapRecord query)
    {
        LambdaQueryWrapper<AssetScrapRecord> wrapper = new LambdaQueryWrapper<AssetScrapRecord>()
                .eq(AssetScrapRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID);
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getScrapNo()))
            {
                wrapper.like(AssetScrapRecord::getScrapNo, query.getScrapNo().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetCode()))
            {
                wrapper.like(AssetScrapRecord::getAssetCode, query.getAssetCode().trim());
            }
            if (query.getAssetId() != null)
            {
                wrapper.eq(AssetScrapRecord::getAssetId, query.getAssetId());
            }
            if (StringUtils.isNotEmpty(query.getApprovalStatus()))
            {
                wrapper.eq(AssetScrapRecord::getApprovalStatus, query.getApprovalStatus());
            }
            // 日期范围沿用 beginTime/endTime 键名，按创建时间过滤；结束日按次日零点开区间
            Map<String, Object> params = query.getParams();
            Date begin = toDateSafely(params.get("beginTime"));
            Date end = toDateSafely(params.get("endTime"));
            if (begin != null)
            {
                wrapper.ge(AssetScrapRecord::getGmtCreate, begin);
            }
            if (end != null)
            {
                wrapper.lt(AssetScrapRecord::getGmtCreate, endExclusive(end));
            }
        }
        wrapper.orderByDesc(AssetScrapRecord::getGmtCreate).orderByDesc(AssetScrapRecord::getId);
        return scrapMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetScrapRecord selectScrapDetail(Long id)
    {
        AssetScrapRecord record = scrapMapper.selectOne(new LambdaQueryWrapper<AssetScrapRecord>()
                .eq(AssetScrapRecord::getId, id)
                .eq(AssetScrapRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID));
        if (record == null)
        {
            throw new ServiceException("报废记录不存在：" + id);
        }
        return record;
    }

    /** 同资产未完结工单（PENDING/REPAIRING） */
    private List<AssetRepairRecord> openRepairs(Long assetId)
    {
        return repairMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetRepairRecord::getAssetId, assetId)
                .in(AssetRepairRecord::getRepairStatus, Arrays.asList(REPAIR_PENDING, REPAIR_IN_PROGRESS)));
    }

    /** 去空白后要求非空，否则抛业务异常 */
    private static String requireText(String value, String message)
    {
        if (StringUtils.isEmpty(value) || value.trim().isEmpty())
        {
            throw new ServiceException(message);
        }
        return value.trim();
    }

    /** 安全地把 params 中的日期值（字符串或 Date）解析为 Date，解析失败返回 null */
    private static Date toDateSafely(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Date)
        {
            return (Date) value;
        }
        return DateUtils.parseDate(value);
    }

    /** 结束日期按「次日零点开区间」处理，避免 yyyy-MM-dd 解析成当日 00:00 后漏掉当天记录 */
    private static Date endExclusive(Date end)
    {
        return Date.from(end.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate().plusDays(1)
                .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
    }
}
