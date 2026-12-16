package com.bory.gad.asset.service.impl;

import java.time.ZoneId;
import java.util.Date;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetChangeRecord;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.dto.AssetChangeDTO;
import com.bory.gad.asset.event.AssetChangeEvent;
import com.bory.gad.asset.mapper.AssetChangeRecordMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.service.IAssetChangeService;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产变更调拨服务实现
 * <p>
 * 口径（design §4.3）：先锁资产行再判定，before 快照一律取库内当前值（不采信前端），
 * after 快照取服务端回填后的名称；资产归属/状态与变更台账同一事务提交。
 * 状态机（design §4.8）：只有 IDLE ⇄ IN_USE 允许从本入口迁移，REPAIRING 由维修流程接管，
 * SCRAPPED 为终态。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class AssetChangeServiceImpl implements IAssetChangeService
{
    private static final String STATUS_IDLE = "IDLE";
    private static final String STATUS_IN_USE = "IN_USE";
    private static final String STATUS_REPAIRING = "REPAIRING";
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** 逻辑删除标记（库内删除值） */
    private static final String DEL_FLAG_DELETED = "2";

    private static final String CHANGE_ALLOCATE = "ALLOCATE";
    private static final String CHANGE_TRANSFER = "TRANSFER";
    private static final String CHANGE_RETURN = "RETURN";
    private static final String CHANGE_STATUS = "STATUS_CHANGE";

    private static final String RULE_CODE_CHANGE = "ASSET_CHANGE";

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetChangeRecordMapper changeRecordMapper;

    @Autowired
    private AssetSiteSupport siteSupport;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private IOrgReadService orgReadService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createChange(AssetChangeDTO dto)
    {
        if (dto == null || dto.getAssetId() == null)
        {
            throw new ServiceException("资产不能为空");
        }
        if (StringUtils.isEmpty(dto.getChangeType()))
        {
            throw new ServiceException("变更类型不能为空");
        }
        // 行锁：同一资产并发登记变更时，before 快照与状态迁移必须串行
        AssetInfo asset = assetInfoMapper.selectByIdForUpdate(dto.getAssetId());
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + dto.getAssetId());
        }
        if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
        {
            throw new ServiceException("已报废资产不允许变更");
        }
        // 状态机（design §4.8）：REPAIRING → IN_USE/IDLE 只能由维修完结核验触发，本入口统一拒绝
        if (STATUS_REPAIRING.equals(asset.getAssetStatus()))
        {
            throw new ServiceException("维修中的资产不允许变更，请先完结维修工单");
        }

        AssetChangeRecord record = new AssetChangeRecord();
        record.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        record.setAssetId(asset.getId());
        record.setAssetCode(asset.getAssetCode());
        record.setAssetName(asset.getAssetName());
        record.setChangeType(dto.getChangeType());
        record.setChangeReason(dto.getChangeReason());
        record.setBeforeStatus(asset.getAssetStatus());
        record.setBeforeDeptId(asset.getDeptId());
        record.setBeforeDeptName(asset.getDeptName());
        record.setBeforeCustodianId(asset.getCustodianId());
        record.setBeforeCustodianName(asset.getCustodianName());
        record.setBeforeSiteId(asset.getSiteId());
        record.setBeforeSiteName(asset.getSiteName());

        Long beforeSiteId = asset.getSiteId();
        String targetStatus = applyChange(asset, dto);
        asset.setAssetStatus(targetStatus);
        // 仅目标地点变化时校验：存量资产落在白名单外时，原地变更不应被卡住（design §4.12）
        if (asset.getSiteId() != null
                && (beforeSiteId == null || !beforeSiteId.equals(asset.getSiteId())))
        {
            siteSupport.requireSiteForCategory(asset.getSiteId(), asset.getAssetCategory());
        }

        // 稀疏更新：只写归属/状态/审计时间，不整行回写（避免旧快照覆盖并发折旧或其它变更）
        int updated = assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, asset.getId())
                .set(AssetInfo::getAssetStatus, asset.getAssetStatus())
                .set(AssetInfo::getDeptId, asset.getDeptId())
                .set(AssetInfo::getDeptName, asset.getDeptName())
                .set(AssetInfo::getCustodianId, asset.getCustodianId())
                .set(AssetInfo::getCustodianName, asset.getCustodianName())
                .set(AssetInfo::getSiteId, asset.getSiteId())
                .set(AssetInfo::getSiteName, asset.getSiteName())
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetInfo::getGmtModified, new Date()));
        if (updated <= 0)
        {
            throw new ServiceException("资产不存在或已删除：" + asset.getId());
        }

        record.setAfterStatus(targetStatus);
        record.setAfterDeptId(asset.getDeptId());
        record.setAfterDeptName(asset.getDeptName());
        record.setAfterCustodianId(asset.getCustodianId());
        record.setAfterCustodianName(asset.getCustodianName());
        record.setAfterSiteId(asset.getSiteId());
        record.setAfterSiteName(asset.getSiteName());
        record.setChangeNo(businessCodeService.generate(RULE_CODE_CHANGE));
        changeRecordMapper.insert(record);
        // 变更单事件：类型原值随事件下发，但目前没有消费方刷新设备的车间/产线/责任人快照
        // （那几个字段在设备侧是运营可编辑的），保留发布是为了让联动策略定下来时不必再改资产域
        eventPublisher.publishEvent(new AssetChangeEvent(asset.getId(), dto.getChangeType()));
        return record.getId();
    }

    @Override
    public IPage<AssetChangeRecord> selectChangePage(Page<AssetChangeRecord> page, AssetChangeRecord query)
    {
        LambdaQueryWrapper<AssetChangeRecord> wrapper = new LambdaQueryWrapper<AssetChangeRecord>()
                .eq(AssetChangeRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID);
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getChangeNo()))
            {
                wrapper.like(AssetChangeRecord::getChangeNo, query.getChangeNo().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetCode()))
            {
                wrapper.like(AssetChangeRecord::getAssetCode, query.getAssetCode().trim());
            }
            if (query.getAssetId() != null)
            {
                wrapper.eq(AssetChangeRecord::getAssetId, query.getAssetId());
            }
            if (StringUtils.isNotEmpty(query.getChangeType()))
            {
                wrapper.eq(AssetChangeRecord::getChangeType, query.getChangeType());
            }
            // 日期范围沿用 addDateRange 的 beginTime/endTime 键名，兼容字符串与 Date；
            // 结束日按次日零点开区间，避免 yyyy-MM-dd 解析成当日 00:00 后漏掉当天记录
            Map<String, Object> params = query.getParams();
            Date begin = toDateSafely(params.get("beginTime"));
            Date end = toDateSafely(params.get("endTime"));
            if (begin != null)
            {
                wrapper.ge(AssetChangeRecord::getGmtCreate, begin);
            }
            if (end != null)
            {
                wrapper.lt(AssetChangeRecord::getGmtCreate, endExclusive(end));
            }
        }
        wrapper.orderByDesc(AssetChangeRecord::getGmtCreate).orderByDesc(AssetChangeRecord::getId);
        return changeRecordMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetChangeRecord selectChangeDetail(Long id)
    {
        AssetChangeRecord record = changeRecordMapper.selectOne(new LambdaQueryWrapper<AssetChangeRecord>()
                .eq(AssetChangeRecord::getId, id)
                .eq(AssetChangeRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID));
        if (record == null)
        {
            throw new ServiceException("变更记录不存在：" + id);
        }
        return record;
    }

    /**
     * 按变更类型校验并就地改写资产归属，返回目标状态。
     */
    private String applyChange(AssetInfo asset, AssetChangeDTO dto)
    {
        switch (dto.getChangeType())
        {
            case CHANGE_ALLOCATE:
                if (dto.getAfterCustodianId() == null)
                {
                    throw new ServiceException("领用必须指定保管人");
                }
                applyCustodian(asset, dto.getAfterCustodianId());
                applyDept(asset, dto.getAfterDeptId());
                applySite(asset, dto.getAfterSiteId());
                return STATUS_IN_USE;
            case CHANGE_TRANSFER:
                boolean deptChanged = dto.getAfterDeptId() != null
                        && !Objects.equals(dto.getAfterDeptId(), asset.getDeptId());
                boolean placeChanged = dto.getAfterSiteId() != null
                        && !Objects.equals(dto.getAfterSiteId(), asset.getSiteId());
                if (!deptChanged && !placeChanged)
                {
                    throw new ServiceException("调拨至少需要变更部门或存放地点");
                }
                if (dto.getAfterCustodianId() != null
                        && !Objects.equals(dto.getAfterCustodianId(), asset.getCustodianId()))
                {
                    throw new ServiceException("调拨不允许更换保管人，请使用领用");
                }
                applyDept(asset, dto.getAfterDeptId());
                applySite(asset, dto.getAfterSiteId());
                return asset.getCustodianId() == null ? STATUS_IDLE : STATUS_IN_USE;
            case CHANGE_RETURN:
                if (asset.getCustodianId() == null)
                {
                    throw new ServiceException("资产当前无保管人，无需退库");
                }
                asset.setCustodianId(null);
                asset.setCustodianName(null);
                applySite(asset, dto.getAfterSiteId());
                return STATUS_IDLE;
            case CHANGE_STATUS:
                if (!STATUS_IDLE.equals(asset.getAssetStatus()) && !STATUS_IN_USE.equals(asset.getAssetStatus()))
                {
                    throw new ServiceException("仅 IDLE / IN_USE 资产允许状态变更");
                }
                if (Objects.equals(dto.getAfterStatus(), asset.getAssetStatus()))
                {
                    throw new ServiceException("资产已处于目标状态");
                }
                if (STATUS_IN_USE.equals(dto.getAfterStatus()))
                {
                    if (asset.getCustodianId() == null)
                    {
                        throw new ServiceException("资产无保管人，请走领用流程");
                    }
                    return STATUS_IN_USE;
                }
                if (STATUS_IDLE.equals(dto.getAfterStatus()))
                {
                    if (asset.getCustodianId() != null)
                    {
                        throw new ServiceException("资产仍存在保管人，请走退库流程");
                    }
                    return STATUS_IDLE;
                }
                throw new ServiceException("状态变更仅支持 IDLE / IN_USE");
            default:
                throw new ServiceException("不支持的变更类型：" + dto.getChangeType());
        }
    }

    /**
     * 回填保管人（ID 非空才处理，null 表示不变）；姓名快照取 cnName，空则登录名。
     */
    private void applyCustodian(AssetInfo asset, Long custodianId)
    {
        if (custodianId == null)
        {
            return;
        }
        SysUser user = userService.selectUserById(custodianId);
        if (user == null)
        {
            throw new ServiceException("保管人不存在：" + custodianId);
        }
        asset.setCustodianId(custodianId);
        asset.setCustodianName(StringUtils.isNotEmpty(user.getCnName()) ? user.getCnName() : user.getUserName());
    }

    /**
     * 回填部门（ID 非空才处理，null 表示不变）。
     */
    private void applyDept(AssetInfo asset, Long deptId)
    {
        if (deptId == null)
        {
            return;
        }
        PlatformOrg dept = orgReadService.getById(deptId);
        if (dept == null)
        {
            throw new ServiceException("部门不存在：" + deptId);
        }
        asset.setDeptId(deptId);
        asset.setDeptName(dept.getOrgName());
    }

    /**
     * 回填存放地点（ID 非空才处理，null 表示不变）；快照取地点全路径。
     */
    private void applySite(AssetInfo asset, Long siteId)
    {
        if (siteId == null)
        {
            return;
        }
        siteSupport.applySite(asset, siteId);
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
        return Date.from(end.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().plusDays(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
