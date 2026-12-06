package com.bory.asset.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetItComputer;
import com.bory.asset.domain.AssetItInfoDevice;
import com.bory.asset.domain.AssetItPortable;
import com.bory.asset.domain.AssetItServer;
import com.bory.asset.domain.AssetTransferLog;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetItComputerMapper;
import com.bory.asset.mapper.AssetItInfoDeviceMapper;
import com.bory.asset.mapper.AssetItPortableMapper;
import com.bory.asset.mapper.AssetItServerMapper;
import com.bory.asset.mapper.AssetTransferLogMapper;
import com.bory.asset.service.IAssetItExtensionService;
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * IT 资产扩展档案与流转服务实现
 * <p>
 * 流转口径：动作驱动主档迁移，before 快照一律取库内当前值，after 状态由服务端按动作推导
 * （不采信前端）；REPAIRING 仅允许维修出库/报废，SCRAPPED 为终态拒绝一切流转；
 * asset_transfer_log 为流转唯一台账，主档更新为稀疏更新（只写状态/归属/审计列）。
 * </p>
 *
 * @author bory
 * @date 2026-12-06
 */
@Service
public class AssetItExtensionServiceImpl implements IAssetItExtensionService
{
    private static final String STATUS_IDLE = "IDLE";
    private static final String STATUS_IN_USE = "IN_USE";
    private static final String STATUS_REPAIRING = "REPAIRING";
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** 逻辑删除标记（库内删除值） */
    private static final String DEL_FLAG_DELETED = "2";

    private static final String ACTION_RECEIVE = "RECEIVE";
    private static final String ACTION_BORROW = "BORROW";
    private static final String ACTION_RETURN = "RETURN";
    private static final String ACTION_TRANSFER = "TRANSFER";
    private static final String ACTION_REPAIR_IN = "REPAIR_IN";
    private static final String ACTION_REPAIR_OUT = "REPAIR_OUT";
    private static final String ACTION_SCRAP = "SCRAP";
    private static final String ACTION_STOCKTAKE_ADJ = "STOCKTAKE_ADJ";

    private static final Set<String> ALLOWED_ACTIONS = Set.of(
            ACTION_RECEIVE, ACTION_BORROW, ACTION_RETURN, ACTION_TRANSFER,
            ACTION_REPAIR_IN, ACTION_REPAIR_OUT, ACTION_SCRAP, ACTION_STOCKTAKE_ADJ);

    private static final String USAGE_MODE_TEMP_BORROW = "TEMP_BORROW";

    private final AssetItInfoDeviceMapper infoDeviceMapper;
    private final AssetItComputerMapper computerMapper;
    private final AssetItServerMapper serverMapper;
    private final AssetItPortableMapper portableMapper;
    private final AssetTransferLogMapper transferLogMapper;
    private final AssetInfoMapper assetInfoMapper;
    private final AssetSiteSupport siteSupport;
    private final ISysUserService userService;
    private final ISysDeptService deptService;

    public AssetItExtensionServiceImpl(
            AssetItInfoDeviceMapper infoDeviceMapper,
            AssetItComputerMapper computerMapper,
            AssetItServerMapper serverMapper,
            AssetItPortableMapper portableMapper,
            AssetTransferLogMapper transferLogMapper,
            AssetInfoMapper assetInfoMapper,
            AssetSiteSupport siteSupport,
            ISysUserService userService,
            ISysDeptService deptService)
    {
        this.infoDeviceMapper = infoDeviceMapper;
        this.computerMapper = computerMapper;
        this.serverMapper = serverMapper;
        this.portableMapper = portableMapper;
        this.transferLogMapper = transferLogMapper;
        this.assetInfoMapper = assetInfoMapper;
        this.siteSupport = siteSupport;
        this.userService = userService;
        this.deptService = deptService;
    }

    @Override
    public AssetItInfoDevice getInfoDeviceByAssetId(Long assetId)
    {
        requireAssetId(assetId);
        return infoDeviceMapper.selectOne(new LambdaQueryWrapper<AssetItInfoDevice>()
                .eq(AssetItInfoDevice::getAssetId, assetId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdateInfoDevice(AssetItInfoDevice entity)
    {
        requireAsset(entity == null ? null : entity.getAssetId());
        if (StringUtils.isEmpty(entity.getDeviceCategory()))
        {
            throw new ServiceException("设备大类不能为空");
        }
        AssetItInfoDevice existing = infoDeviceMapper.selectOne(new LambdaQueryWrapper<AssetItInfoDevice>()
                .eq(AssetItInfoDevice::getAssetId, entity.getAssetId()));
        if (existing != null)
        {
            entity.setId(existing.getId());
            return infoDeviceMapper.updateById(entity) > 0;
        }
        return infoDeviceMapper.insert(entity) > 0;
    }

    @Override
    public AssetItComputer getComputerByAssetId(Long assetId)
    {
        requireAssetId(assetId);
        return computerMapper.selectOne(new LambdaQueryWrapper<AssetItComputer>()
                .eq(AssetItComputer::getAssetId, assetId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdateComputer(AssetItComputer entity)
    {
        requireAsset(entity == null ? null : entity.getAssetId());
        if (StringUtils.isEmpty(entity.getHostname()))
        {
            throw new ServiceException("主机名不能为空");
        }
        if (StringUtils.isEmpty(entity.getCpuModel()))
        {
            throw new ServiceException("CPU型号不能为空");
        }
        if (entity.getCpuCores() != null && entity.getCpuThreads() == null)
        {
            entity.setCpuThreads(entity.getCpuCores() * 2);
        }
        AssetItComputer existing = computerMapper.selectOne(new LambdaQueryWrapper<AssetItComputer>()
                .eq(AssetItComputer::getAssetId, entity.getAssetId()));
        if (existing != null)
        {
            entity.setId(existing.getId());
            return computerMapper.updateById(entity) > 0;
        }
        return computerMapper.insert(entity) > 0;
    }

    @Override
    public AssetItServer getServerByAssetId(Long assetId)
    {
        requireAssetId(assetId);
        return serverMapper.selectOne(new LambdaQueryWrapper<AssetItServer>()
                .eq(AssetItServer::getAssetId, assetId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdateServer(AssetItServer entity)
    {
        requireAsset(entity == null ? null : entity.getAssetId());
        validateServer(entity);
        int computedEndU = entity.getStartU() + entity.getRackUnits() - 1;
        entity.setEndU(computedEndU);
        // 同机柜 U 位区间冲突：existing.start_u <= newEnd AND existing.end_u >= newStart
        long conflictCount = serverMapper.selectCount(new LambdaQueryWrapper<AssetItServer>()
                .eq(AssetItServer::getCabinetNo, entity.getCabinetNo().trim())
                .le(AssetItServer::getStartU, computedEndU)
                .ge(AssetItServer::getEndU, entity.getStartU())
                .ne(AssetItServer::getAssetId, entity.getAssetId()));
        if (conflictCount > 0)
        {
            throw new ServiceException("机柜 " + entity.getCabinetNo() + " 的 U 位区间存在占用冲突");
        }
        AssetItServer existing = serverMapper.selectOne(new LambdaQueryWrapper<AssetItServer>()
                .eq(AssetItServer::getAssetId, entity.getAssetId()));
        if (existing != null)
        {
            entity.setId(existing.getId());
            return serverMapper.updateById(entity) > 0;
        }
        return serverMapper.insert(entity) > 0;
    }

    @Override
    public AssetItPortable getPortableByAssetId(Long assetId)
    {
        requireAssetId(assetId);
        return portableMapper.selectOne(new LambdaQueryWrapper<AssetItPortable>()
                .eq(AssetItPortable::getAssetId, assetId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdatePortable(AssetItPortable entity)
    {
        requireAsset(entity == null ? null : entity.getAssetId());
        if (StringUtils.isEmpty(entity.getDeviceType()))
        {
            throw new ServiceException("便携类型不能为空");
        }
        if (USAGE_MODE_TEMP_BORROW.equals(entity.getUsageMode()) && entity.getExpectedReturnDate() == null)
        {
            throw new ServiceException("短期借用模式下预计归还日期不能为空");
        }
        AssetItPortable existing = portableMapper.selectOne(new LambdaQueryWrapper<AssetItPortable>()
                .eq(AssetItPortable::getAssetId, entity.getAssetId()));
        if (existing != null)
        {
            entity.setId(existing.getId());
            return portableMapper.updateById(entity) > 0;
        }
        return portableMapper.insert(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AssetTransferLog executeTransfer(AssetTransferLog log)
    {
        if (log == null || log.getAssetId() == null || StringUtils.isEmpty(log.getActionType()))
        {
            throw new ServiceException("资产ID与流转动作不能为空");
        }
        String action = log.getActionType().trim();
        if (!ALLOWED_ACTIONS.contains(action))
        {
            throw new ServiceException("不支持的流转动作：" + action);
        }

        // 行锁：同一资产并发登记流转时，before 快照与状态迁移必须串行
        AssetInfo asset = assetInfoMapper.selectByIdForUpdate(log.getAssetId());
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + log.getAssetId());
        }
        String beforeStatus = asset.getAssetStatus();
        if (STATUS_SCRAPPED.equals(beforeStatus))
        {
            throw new ServiceException("已报废资产不允许流转");
        }
        if (STATUS_REPAIRING.equals(beforeStatus)
                && !ACTION_REPAIR_OUT.equals(action) && !ACTION_SCRAP.equals(action))
        {
            throw new ServiceException("维修中的资产仅允许维修出库或报废");
        }

        // from 快照取库内当前值（先于归属改写）
        Long fromDeptId = asset.getDeptId();
        String fromDeptName = asset.getDeptName();
        Long fromCustodianId = asset.getCustodianId();
        String fromCustodianName = asset.getCustodianName();
        Long fromSiteId = asset.getSiteId();
        String fromSiteName = asset.getSiteName();

        String afterStatus;
        switch (action)
        {
            case ACTION_RECEIVE:
            {
                if (log.getToUserId() == null)
                {
                    throw new ServiceException("领用必须指定使用人");
                }
                applyUser(asset, log.getToUserId());
                applyDept(asset, log.getToDeptId());
                applySite(asset, log.getToPlaceId());
                afterStatus = STATUS_IN_USE;
                break;
            }
            case ACTION_BORROW:
            {
                if (log.getToUserId() == null)
                {
                    throw new ServiceException("借用必须指定使用人");
                }
                if (log.getExpectedReturnDate() == null)
                {
                    throw new ServiceException("借用必须填写预计归还日期");
                }
                applyUser(asset, log.getToUserId());
                applyDept(asset, log.getToDeptId());
                applySite(asset, log.getToPlaceId());
                afterStatus = STATUS_IN_USE;
                break;
            }
            case ACTION_RETURN:
            {
                if (asset.getCustodianId() == null)
                {
                    throw new ServiceException("资产当前无保管人，无需归还");
                }
                asset.setCustodianId(null);
                asset.setCustodianName(null);
                applySite(asset, log.getToPlaceId());
                afterStatus = STATUS_IDLE;
                if (log.getActualReturnDate() == null)
                {
                    log.setActualReturnDate(LocalDate.now());
                }
                break;
            }
            case ACTION_TRANSFER:
            {
                boolean deptChanged = log.getToDeptId() != null
                        && !Objects.equals(log.getToDeptId(), asset.getDeptId());
                boolean placeChanged = log.getToPlaceId() != null
                        && !Objects.equals(log.getToPlaceId(), asset.getSiteId());
                if (!deptChanged && !placeChanged)
                {
                    throw new ServiceException("调拨至少需要变更部门或存放地点");
                }
                if (log.getToUserId() != null
                        && !Objects.equals(log.getToUserId(), asset.getCustodianId()))
                {
                    throw new ServiceException("调拨不允许更换保管人，请使用领用/借用");
                }
                applyDept(asset, log.getToDeptId());
                applySite(asset, log.getToPlaceId());
                afterStatus = asset.getCustodianId() == null ? STATUS_IDLE : STATUS_IN_USE;
                break;
            }
            case ACTION_REPAIR_IN:
                afterStatus = STATUS_REPAIRING;
                break;
            case ACTION_REPAIR_OUT:
                afterStatus = asset.getCustodianId() == null ? STATUS_IDLE : STATUS_IN_USE;
                break;
            case ACTION_SCRAP:
                afterStatus = STATUS_SCRAPPED;
                break;
            case ACTION_STOCKTAKE_ADJ:
                afterStatus = beforeStatus;
                break;
            default:
                throw new ServiceException("不支持的流转动作：" + action);
        }

        // 单号/经办人/时间兜底，服务端写 after 快照
        if (StringUtils.isEmpty(log.getTransferNo()))
        {
            log.setTransferNo(nextTransferNo());
        }
        if (log.getActionTime() == null)
        {
            log.setActionTime(LocalDateTime.now());
        }
        if (log.getHandlerId() == null)
        {
            log.setHandlerId(AssetAuditSupport.currentUserId());
        }
        if (StringUtils.isEmpty(log.getHandlerName()))
        {
            log.setHandlerName(AssetAuditSupport.currentOperatorName());
        }
        log.setBeforeStatus(beforeStatus);
        log.setAfterStatus(afterStatus);
        log.setFromDeptId(fromDeptId);
        log.setFromDeptName(fromDeptName);
        log.setFromUserId(fromCustodianId);
        log.setFromUserName(fromCustodianName);
        log.setFromPlaceId(fromSiteId);
        log.setFromLocation(fromSiteName);
        // to 快照以服务端回填结果为准（未变更时保持前端原文）
        if (asset.getDeptId() != null)
        {
            log.setToDeptName(asset.getDeptName());
        }
        if (asset.getCustodianId() != null)
        {
            log.setToUserId(asset.getCustodianId());
            log.setToUserName(asset.getCustodianName());
        }
        else
        {
            log.setToUserId(null);
            log.setToUserName(null);
        }
        if (asset.getSiteId() != null)
        {
            log.setToLocation(asset.getSiteName());
        }

        // 稀疏更新主档：状态/归属/审计列
        int updated = assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, asset.getId())
                .set(AssetInfo::getAssetStatus, afterStatus)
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

        transferLogMapper.insert(log);
        return log;
    }

    @Override
    public List<AssetTransferLog> listTransferLogsByAssetId(Long assetId)
    {
        requireAssetId(assetId);
        return transferLogMapper.selectList(new LambdaQueryWrapper<AssetTransferLog>()
                .eq(AssetTransferLog::getAssetId, assetId)
                .orderByDesc(AssetTransferLog::getActionTime)
                .orderByDesc(AssetTransferLog::getId));
    }

    /** 资产必须存在且未删除 */
    private void requireAsset(Long assetId)
    {
        requireAssetId(assetId);
        AssetInfo asset = assetInfoMapper.selectById(assetId);
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + assetId);
        }
    }

    private void requireAssetId(Long assetId)
    {
        if (assetId == null)
        {
            throw new ServiceException("关联主资产 assetId 不能为空");
        }
    }

    private void validateServer(AssetItServer entity)
    {
        if (StringUtils.isEmpty(entity.getHostname()))
        {
            throw new ServiceException("服务器主机名不能为空");
        }
        if (StringUtils.isEmpty(entity.getCabinetNo()))
        {
            throw new ServiceException("机柜编号不能为空");
        }
        if (entity.getStartU() == null || entity.getRackUnits() == null)
        {
            throw new ServiceException("起始U位与占用U数不能为空");
        }
        if (entity.getStartU() < 1 || entity.getRackUnits() < 1)
        {
            throw new ServiceException("U位与占用U数必须大于 0");
        }
        if (StringUtils.isEmpty(entity.getBusinessSystem()))
        {
            throw new ServiceException("承载业务不能为空");
        }
        if (StringUtils.isEmpty(entity.getSaOwnerName()))
        {
            throw new ServiceException("系统管理员不能为空");
        }
        if (StringUtils.isEmpty(entity.getCpuModel()))
        {
            throw new ServiceException("CPU型号不能为空");
        }
        if (StringUtils.isEmpty(entity.getStorageRaidConfig()))
        {
            throw new ServiceException("存储RAID配置不能为空");
        }
    }

    /** 回填使用人（ID 必填）；姓名快照取 cnName，空则登录名 */
    private void applyUser(AssetInfo asset, Long userId)
    {
        SysUser user = userService.selectUserById(userId);
        if (user == null)
        {
            throw new ServiceException("使用人不存在：" + userId);
        }
        asset.setCustodianId(userId);
        asset.setCustodianName(StringUtils.isNotEmpty(user.getCnName()) ? user.getCnName() : user.getUserName());
    }

    /** 回填部门（ID 非空才处理，null 表示不变） */
    private void applyDept(AssetInfo asset, Long deptId)
    {
        if (deptId == null)
        {
            return;
        }
        SysDept dept = deptService.selectDeptById(deptId);
        if (dept == null)
        {
            throw new ServiceException("部门不存在：" + deptId);
        }
        asset.setDeptId(deptId);
        asset.setDeptName(dept.getDeptName());
    }

    /** 回填存放地点（ID 非空才处理）；变更时校验分类用途白名单，快照取全路径 */
    private void applySite(AssetInfo asset, Long siteId)
    {
        if (siteId == null)
        {
            return;
        }
        if (!Objects.equals(siteId, asset.getSiteId()))
        {
            siteSupport.requireSiteForCategory(siteId, asset.getAssetCategory());
        }
        siteSupport.applySite(asset, siteId);
    }

    /** 流转单号：TR + yyyyMMdd + 4 位随机（唯一键 uk_transfer_no_active 兜底并发） */
    private String nextTransferNo()
    {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        int rand = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "TR" + datePart + rand;
    }
}
