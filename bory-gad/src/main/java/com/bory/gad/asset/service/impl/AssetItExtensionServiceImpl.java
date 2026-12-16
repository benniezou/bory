package com.bory.gad.asset.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.gad.asset.domain.AssetComputerConfigHistory;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.AssetItComputer;
import com.bory.gad.asset.domain.AssetItInfoDevice;
import com.bory.gad.asset.domain.AssetItPortable;
import com.bory.gad.asset.domain.AssetServerConfigHistory;
import com.bory.gad.asset.domain.AssetServerInfo;
import com.bory.gad.asset.domain.AssetTransferLog;
import com.bory.gad.asset.domain.vo.ItEquipmentLinkVO;
import com.bory.gad.asset.domain.vo.ItServerDetailVO;
import com.bory.gad.asset.mapper.AssetComputerConfigHistoryMapper;
import com.bory.gad.asset.mapper.AssetEquipmentLinkMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.mapper.AssetItComputerMapper;
import com.bory.gad.asset.mapper.AssetItInfoDeviceMapper;
import com.bory.gad.asset.mapper.AssetItPortableMapper;
import com.bory.gad.asset.mapper.AssetServerConfigHistoryMapper;
import com.bory.gad.asset.mapper.AssetServerInfoMapper;
import com.bory.gad.asset.mapper.AssetTransferLogMapper;
import com.bory.gad.asset.service.IAssetItExtensionService;
import com.bory.gad.asset.service.IAssetServerInfoService;
import com.bory.gad.asset.service.impl.support.AssetDeviceCodeSupport;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;
import com.bory.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * IT 资产扩展档案与流转服务实现
 * <p>
 * 流转口径：动作驱动主档迁移，before/after 快照均取服务端结果（不采信前端）；
 * 维修与报废不走本入口——维修唯一出口为 EAM 报修、报废唯一出口为 IAssetScrapService，
 * 避免绕开维修工单闭环与报废单台账；REPAIRING 下仅允许盘点调整（只记台账不改状态），
 * SCRAPPED 为终态拒绝一切流转；asset_transfer_log 为流转唯一台账，
 * 主档更新为稀疏更新（只写状态/归属/审计列）。</p>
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
    private static final String ACTION_STOCKTAKE_ADJ = "STOCKTAKE_ADJ";

    /**
     * 流转动作白名单：维修（REPAIR_IN/REPAIR_OUT）与报废（SCRAP）不在此列，
     * 二者分别只能经 EAM 维修工单与报废单办理，防止绕开既有状态机与台账。
     */
    private static final Set<String> ALLOWED_ACTIONS = Set.of(
            ACTION_RECEIVE, ACTION_BORROW, ACTION_RETURN, ACTION_TRANSFER, ACTION_STOCKTAKE_ADJ);

    /** 编码中心规则：资产流转单号 */
    private static final String RULE_CODE_TRANSFER = "ASSET_TRANSFER";

    /** 标准机柜 U 位上限（高密机柜留量，末位 U 不得超过该值） */
    private static final int MAX_CABINET_U = 48;

    /** 信息设备大类白名单（与 08 DDL 列注释枚举一致） */
    private static final Set<String> INFO_DEVICE_CATEGORIES =
            Set.of("NETWORK", "SECURITY", "PERIPHERAL", "AV", "STORAGE", "OTHER");

    private static final String USAGE_MODE_TEMP_BORROW = "TEMP_BORROW";

    /** MAC 地址：AA:BB:CC:DD:EE:FF 或 AA-BB-CC-DD-EE-FF（分隔符须一致） */
    private static final Pattern MAC_PATTERN = Pattern.compile("^[0-9A-Fa-f]{2}([-:][0-9A-Fa-f]{2}){5}$");

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    private static final Pattern IPV6_PATTERN = Pattern.compile(
            "^(([0-9A-Fa-f]{1,4}:){7}[0-9A-Fa-f]{1,4}"
            + "|([0-9A-Fa-f]{1,4}:){1,7}:"
            + "|([0-9A-Fa-f]{1,4}:){1,6}:[0-9A-Fa-f]{1,4}"
            + "|([0-9A-Fa-f]{1,4}:){1,5}(:[0-9A-Fa-f]{1,4}){1,2}"
            + "|([0-9A-Fa-f]{1,4}:){1,4}(:[0-9A-Fa-f]{1,4}){1,3}"
            + "|([0-9A-Fa-f]{1,4}:){1,3}(:[0-9A-Fa-f]{1,4}){1,4}"
            + "|([0-9A-Fa-f]{1,4}:){1,2}(:[0-9A-Fa-f]{1,4}){1,5}"
            + "|[0-9A-Fa-f]{1,4}:((:[0-9A-Fa-f]{1,4}){1,6})"
            + "|:((:[0-9A-Fa-f]{1,4}){1,7}|:))$");

    private final AssetItInfoDeviceMapper infoDeviceMapper;
    private final AssetItComputerMapper computerMapper;
    private final AssetServerInfoMapper serverMapper;
    private final AssetItPortableMapper portableMapper;
    private final AssetTransferLogMapper transferLogMapper;
    private final AssetInfoMapper assetInfoMapper;
    private final AssetEquipmentLinkMapper equipmentLinkMapper;
    private final AssetComputerConfigHistoryMapper computerConfigHistoryMapper;
    private final AssetServerConfigHistoryMapper serverConfigHistoryMapper;
    private final AssetConfigSnapshotSupport snapshotSupport;
    private final AssetSiteSupport siteSupport;
    private final ISysUserService userService;
    private final IOrgReadService orgReadService;
    private final IBusinessCodeService businessCodeService;
    private final IAssetServerInfoService serverInfoService;
    private final AssetDeviceCodeSupport deviceCodeSupport;

    public AssetItExtensionServiceImpl(
            AssetItInfoDeviceMapper infoDeviceMapper,
            AssetItComputerMapper computerMapper,
            AssetServerInfoMapper serverMapper,
            AssetItPortableMapper portableMapper,
            AssetTransferLogMapper transferLogMapper,
            AssetInfoMapper assetInfoMapper,
            AssetEquipmentLinkMapper equipmentLinkMapper,
            AssetComputerConfigHistoryMapper computerConfigHistoryMapper,
            AssetServerConfigHistoryMapper serverConfigHistoryMapper,
            AssetConfigSnapshotSupport snapshotSupport,
            AssetSiteSupport siteSupport,
            ISysUserService userService,
            IOrgReadService orgReadService,
            IBusinessCodeService businessCodeService,
            IAssetServerInfoService serverInfoService,
            AssetDeviceCodeSupport deviceCodeSupport)
    {
        this.infoDeviceMapper = infoDeviceMapper;
        this.computerMapper = computerMapper;
        this.serverMapper = serverMapper;
        this.portableMapper = portableMapper;
        this.transferLogMapper = transferLogMapper;
        this.assetInfoMapper = assetInfoMapper;
        this.equipmentLinkMapper = equipmentLinkMapper;
        this.computerConfigHistoryMapper = computerConfigHistoryMapper;
        this.serverConfigHistoryMapper = serverConfigHistoryMapper;
        this.snapshotSupport = snapshotSupport;
        this.siteSupport = siteSupport;
        this.userService = userService;
        this.orgReadService = orgReadService;
        this.businessCodeService = businessCodeService;
        this.serverInfoService = serverInfoService;
        this.deviceCodeSupport = deviceCodeSupport;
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
        sanitizeForSave(entity);
        entity.setId(null);
        entity.setDelFlag(null);
        entity.setUpdateByName(null);
        entity.setEquipmentId(equipmentIdOf(entity.getAssetId()));
        if (StringUtils.isEmpty(entity.getDeviceCategory()))
        {
            throw new ServiceException("设备大类不能为空");
        }
        if (!INFO_DEVICE_CATEGORIES.contains(entity.getDeviceCategory()))
        {
            throw new ServiceException("设备大类不合法：" + entity.getDeviceCategory());
        }
        AssetItInfoDevice existing = infoDeviceMapper.selectOne(new LambdaQueryWrapper<AssetItInfoDevice>()
                .eq(AssetItInfoDevice::getAssetId, entity.getAssetId()));
        entity.setDeviceCode(deviceCodeSupport.ensure(
                existing != null ? existing.getDeviceCode() : entity.getDeviceCode()));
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
        sanitizeForSave(entity);
        entity.setId(null);
        entity.setDelFlag(null);
        entity.setUpdateByName(null);
        ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(entity.getAssetId());
        entity.setEquipmentId(link == null ? null : link.getEquipmentId());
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
        entity.setWiredMac(StringUtils.trim(entity.getWiredMac()));
        entity.setWirelessMac(StringUtils.trim(entity.getWirelessMac()));
        entity.setIpAddress(StringUtils.trim(entity.getIpAddress()));
        validateMac(entity.getWiredMac(), "有线MAC地址");
        validateMac(entity.getWirelessMac(), "无线MAC地址");
        validateIp(entity.getIpAddress(), "IP地址");
        AssetItComputer existing = computerMapper.selectOne(new LambdaQueryWrapper<AssetItComputer>()
                .eq(AssetItComputer::getAssetId, entity.getAssetId()));
        entity.setDeviceCode(deviceCodeSupport.ensure(
                existing != null ? existing.getDeviceCode() : entity.getDeviceCode()));
        if (existing != null)
        {
            Map<String, Object> before = snapshotSupport.computer(existing);
            AssetItComputer merged = mergeComputer(existing, entity);
            merged.setId(existing.getId());
            merged.setEquipmentId(entity.getEquipmentId() != null
                    ? entity.getEquipmentId() : existing.getEquipmentId());
            boolean updated = computerMapper.updateById(merged) > 0;
            Map<String, Object> after = snapshotSupport.computer(merged);
            if (updated && !Objects.equals(before, after))
            {
                writeComputerHistory(merged, link, before, after, "电脑档案配置变更");
            }
            return updated;
        }
        boolean inserted = computerMapper.insert(entity) > 0;
        if (inserted)
        {
            writeComputerHistory(entity, link, null, snapshotSupport.computer(entity), "初始建档配置");
        }
        return inserted;
    }

    @Override
    public AssetServerInfo getServerByAssetId(Long assetId)
    {
        requireAssetId(assetId);
        return serverMapper.selectOne(new LambdaQueryWrapper<AssetServerInfo>()
                .eq(AssetServerInfo::getAssetId, assetId));
    }

    @Override
    public ItServerDetailVO getServerDetailByAssetId(Long assetId)
    {
        AssetServerInfo server = getServerByAssetId(assetId);
        if (server == null)
        {
            throw new ServiceException("该资产尚未建立服务器档案: assetId=" + assetId);
        }
        ItServerDetailVO detail = new ItServerDetailVO();
        detail.setAsset(assetInfoMapper.selectById(assetId));
        detail.setServer(server);
        detail.setDisks(serverInfoService.listDisks(server.getId()));
        detail.setNetworks(serverInfoService.listNetworks(server.getId()));
        detail.setServices(serverInfoService.listServices(server.getId()));
        detail.setConfigHistory(serverInfoService.listConfigHistory(server.getId()));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdateServer(AssetServerInfo entity)
    {
        requireAsset(entity == null ? null : entity.getAssetId());
        sanitizeForSave(entity);
        entity.setId(null);
        entity.setIsDeleted(null);
        entity.setUpdateByName(null);
        // 机柜号归一化：避免尾随空格在 NO PAD 排序规则下绕过 U 位冲突检测
        if (entity.getCabinetNo() != null)
        {
            entity.setCabinetNo(entity.getCabinetNo().trim());
        }
        validateServer(entity);
        int computedEndU = entity.getStartU() + entity.getRackUnits() - 1;
        entity.setEndU(computedEndU);
        // 同机柜 U 位区间冲突：existing.start_u <= newEnd AND existing.end_u >= newStart
        long conflictCount = serverMapper.selectCount(new LambdaQueryWrapper<AssetServerInfo>()
                .eq(AssetServerInfo::getCabinetNo, entity.getCabinetNo())
                .le(AssetServerInfo::getStartU, computedEndU)
                .ge(AssetServerInfo::getEndU, entity.getStartU())
                .ne(AssetServerInfo::getAssetId, entity.getAssetId()));
        if (conflictCount > 0)
        {
            throw new ServiceException("机柜 " + entity.getCabinetNo() + " 的 U 位区间存在占用冲突");
        }
        ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(entity.getAssetId());
        AssetInfo asset = assetInfoMapper.selectById(entity.getAssetId());
        AssetServerInfo existing = serverMapper.selectOne(new LambdaQueryWrapper<AssetServerInfo>()
                .eq(AssetServerInfo::getAssetId, entity.getAssetId()));
        entity.setDeviceCode(deviceCodeSupport.ensure(
                existing != null ? existing.getDeviceCode() : entity.getDeviceCode()));
        if (existing != null)
        {
            Map<String, Object> before = snapshotSupport.server(existing);
            AssetServerInfo merged = mergeServer(existing, entity);
            merged.setId(existing.getId());
            merged.setEquipmentId(link != null ? link.getEquipmentId() : existing.getEquipmentId());
            boolean updated = serverMapper.updateById(merged) > 0;
            Map<String, Object> after = snapshotSupport.server(merged);
            if (updated && !Objects.equals(before, after))
            {
                writeServerHistory(merged, before, after, "服务器档案配置变更");
            }
            return updated;
        }
        fillServerIdentity(entity, asset, link);
        boolean inserted = serverMapper.insert(entity) > 0;
        if (inserted)
        {
            writeServerHistory(entity, null, snapshotSupport.server(entity), "初始建档配置");
        }
        return inserted;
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
        sanitizeForSave(entity);
        entity.setId(null);
        entity.setDelFlag(null);
        entity.setUpdateByName(null);
        entity.setEquipmentId(equipmentIdOf(entity.getAssetId()));
        if (StringUtils.isEmpty(entity.getDeviceType()))
        {
            throw new ServiceException("便携类型不能为空");
        }
        if (USAGE_MODE_TEMP_BORROW.equals(entity.getUsageMode()) && entity.getExpectedReturnDate() == null)
        {
            throw new ServiceException("短期借用模式下预计归还日期不能为空");
        }
        entity.setWifiMac(StringUtils.trim(entity.getWifiMac()));
        entity.setWiredMac(StringUtils.trim(entity.getWiredMac()));
        validateMac(entity.getWifiMac(), "Wi-Fi MAC地址");
        validateMac(entity.getWiredMac(), "有线MAC地址");
        AssetItPortable existing = portableMapper.selectOne(new LambdaQueryWrapper<AssetItPortable>()
                .eq(AssetItPortable::getAssetId, entity.getAssetId()));
        entity.setDeviceCode(deviceCodeSupport.ensure(
                existing != null ? existing.getDeviceCode() : entity.getDeviceCode()));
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
        log.setActionType(action);
        // 单号与经办人由服务端生成，前端不得指定；主键/逻辑删除/审计列一律重写（防伪造）
        log.setId(null);
        log.setTransferNo(null);
        log.setHandlerId(AssetAuditSupport.currentUserId());
        log.setHandlerName(AssetAuditSupport.currentOperatorName());
        log.setApproverName(null);
        log.setDelFlag(null);
        log.setCreateBy(null);
        log.setGmtCreate(null);
        log.setUpdateBy(null);
        log.setUpdateByName(null);
        log.setGmtModified(null);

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
        if (STATUS_REPAIRING.equals(beforeStatus) && !ACTION_STOCKTAKE_ADJ.equals(action))
        {
            throw new ServiceException("维修中的资产仅允许盘点调整，维修出库请走 EAM 维修工单");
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
            case ACTION_STOCKTAKE_ADJ:
            {
                if (StringUtils.isEmpty(log.getReason()))
                {
                    throw new ServiceException("盘点调整必须填写调整原因");
                }
                afterStatus = beforeStatus;
                break;
            }
            default:
                throw new ServiceException("不支持的流转动作：" + action);
        }

        // 单号由编码中心统一发放（规则 ASSET_TRANSFER，唯一索引兜底）
        log.setTransferNo(businessCodeService.generate(RULE_CODE_TRANSFER));
        if (log.getActionTime() == null)
        {
            log.setActionTime(LocalDateTime.now());
        }
        log.setBeforeStatus(beforeStatus);
        log.setAfterStatus(afterStatus);
        log.setFromDeptId(fromDeptId);
        log.setFromDeptName(fromDeptName);
        log.setFromUserId(fromCustodianId);
        log.setFromUserName(fromCustodianName);
        log.setFromPlaceId(fromSiteId);
        log.setFromLocation(fromSiteName);
        // to 快照一律取主档更新后的结果（服务端回填，不采信前端原文）
        log.setToDeptId(asset.getDeptId());
        log.setToDeptName(asset.getDeptName());
        log.setToUserId(asset.getCustodianId());
        log.setToUserName(asset.getCustodianName());
        log.setToPlaceId(asset.getSiteId());
        log.setToLocation(asset.getSiteName());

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

    private void validateServer(AssetServerInfo entity)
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
        if (entity.getStartU() + entity.getRackUnits() - 1 > MAX_CABINET_U)
        {
            throw new ServiceException("U位区间超出机柜上限（末位U不得超过 " + MAX_CABINET_U + "）");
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

    /** 空值放行（面板允许留空），非空必须为 AA:BB:CC:DD:EE:FF 或 AA-BB-CC-DD-EE-FF */
    private void validateMac(String value, String fieldLabel)
    {
        if (StringUtils.isEmpty(value))
        {
            return;
        }
        if (!MAC_PATTERN.matcher(value).matches())
        {
            throw new ServiceException(fieldLabel + "格式不正确，示例：00:1A:2B:3C:4D:5E");
        }
    }

    /** 空值放行，非空接受 IPv4 或 IPv6 */
    private void validateIp(String value, String fieldLabel)
    {
        if (StringUtils.isEmpty(value))
        {
            return;
        }
        if (IPV4_PATTERN.matcher(value).matches() || IPV6_PATTERN.matcher(value).matches())
        {
            return;
        }
        throw new ServiceException(fieldLabel + "格式不正确，应为 IPv4（如 192.168.1.10）或 IPv6 地址");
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
        PlatformOrg dept = orgReadService.getById(deptId);
        if (dept == null)
        {
            throw new ServiceException("部门不存在：" + deptId);
        }
        asset.setDeptId(deptId);
        asset.setDeptName(dept.getOrgName());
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

    /** 设备身份ID（md_equipment.id）；资产未登记身份时返回 null（equipment_id 可空） */
    private Long equipmentIdOf(Long assetId)
    {
        ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(assetId);
        return link == null ? null : link.getEquipmentId();
    }

    /**
     * 新建服务器档案时补齐 asset_server_info 的 NOT NULL 身份列：
     * 编号/名称取设备身份（无身份时回落资产），组织归属取身份行，类型/状态给业务默认值。
     */
    private void fillServerIdentity(AssetServerInfo target, AssetInfo asset, ItEquipmentLinkVO link)
    {
        target.setEquipmentId(link == null ? null : link.getEquipmentId());
        target.setCompanyId(link != null && link.getCompanyId() != null ? link.getCompanyId() : 0L);
        target.setFactoryId(link != null && link.getFactoryId() != null ? link.getFactoryId() : 0L);
        target.setPlantCode(link != null && link.getPlantCode() != null ? link.getPlantCode() : "");
        target.setServerCode(truncate(
                firstNonEmpty(link == null ? null : link.getEquipmentCode(), asset.getAssetCode()), 64));
        target.setServerName(truncate(
                firstNonEmpty(link == null ? null : link.getEquipmentName(), asset.getAssetName()), 128));
        if (StringUtils.isEmpty(target.getServerType()))
        {
            target.setServerType("PHYSICAL");
        }
        if (StringUtils.isEmpty(target.getServiceStatus()))
        {
            target.setServiceStatus("RUNNING");
        }
    }

    /** 面板保存为部分提交：非空字段覆盖既有行，空字段保留库内值（与 updateById 的 NOT_NULL 策略一致） */
    private AssetItComputer mergeComputer(AssetItComputer existing, AssetItComputer incoming)
    {
        existing.setHostname(incoming.getHostname());
        existing.setDomainStatus(incoming.getDomainStatus() != null ? incoming.getDomainStatus() : existing.getDomainStatus());
        existing.setComputerType(incoming.getComputerType() != null ? incoming.getComputerType() : existing.getComputerType());
        existing.setChassisForm(incoming.getChassisForm() != null ? incoming.getChassisForm() : existing.getChassisForm());
        existing.setCpuModel(incoming.getCpuModel());
        existing.setCpuCores(incoming.getCpuCores() != null ? incoming.getCpuCores() : existing.getCpuCores());
        existing.setCpuThreads(incoming.getCpuThreads() != null ? incoming.getCpuThreads() : existing.getCpuThreads());
        existing.setMemoryGb(incoming.getMemoryGb() != null ? incoming.getMemoryGb() : existing.getMemoryGb());
        existing.setMemoryDetail(incoming.getMemoryDetail() != null ? incoming.getMemoryDetail() : existing.getMemoryDetail());
        existing.setSysDiskType(incoming.getSysDiskType() != null ? incoming.getSysDiskType() : existing.getSysDiskType());
        existing.setSysDiskGb(incoming.getSysDiskGb() != null ? incoming.getSysDiskGb() : existing.getSysDiskGb());
        existing.setDataDiskGb(incoming.getDataDiskGb() != null ? incoming.getDataDiskGb() : existing.getDataDiskGb());
        existing.setGpuModel(incoming.getGpuModel() != null ? incoming.getGpuModel() : existing.getGpuModel());
        existing.setMotherboard(incoming.getMotherboard() != null ? incoming.getMotherboard() : existing.getMotherboard());
        existing.setMonitorAssetIds(incoming.getMonitorAssetIds() != null ? incoming.getMonitorAssetIds() : existing.getMonitorAssetIds());
        existing.setWiredMac(incoming.getWiredMac() != null ? incoming.getWiredMac() : existing.getWiredMac());
        existing.setWirelessMac(incoming.getWirelessMac() != null ? incoming.getWirelessMac() : existing.getWirelessMac());
        existing.setIpAddress(incoming.getIpAddress() != null ? incoming.getIpAddress() : existing.getIpAddress());
        existing.setIpAssignMode(incoming.getIpAssignMode() != null ? incoming.getIpAssignMode() : existing.getIpAssignMode());
        existing.setOsVersion(incoming.getOsVersion() != null ? incoming.getOsVersion() : existing.getOsVersion());
        existing.setOsLicenseType(incoming.getOsLicenseType() != null ? incoming.getOsLicenseType() : existing.getOsLicenseType());
        existing.setEdrStatus(incoming.getEdrStatus() != null ? incoming.getEdrStatus() : existing.getEdrStatus());
        existing.setUsbPolicy(incoming.getUsbPolicy() != null ? incoming.getUsbPolicy() : existing.getUsbPolicy());
        existing.setDiskEncryptionStatus(incoming.getDiskEncryptionStatus() != null ? incoming.getDiskEncryptionStatus() : existing.getDiskEncryptionStatus());
        if (incoming.getRemark() != null)
        {
            existing.setRemark(incoming.getRemark());
        }
        if (incoming.getUpdateBy() != null)
        {
            existing.setUpdateBy(incoming.getUpdateBy());
        }
        return existing;
    }

    /** 服务器面板保存的部分提交合并（equipmentId 一律由服务端解析，不采信前端） */
    private AssetServerInfo mergeServer(AssetServerInfo existing, AssetServerInfo incoming)
    {
        if (StringUtils.isNotEmpty(incoming.getServerCode()))
        {
            existing.setServerCode(incoming.getServerCode().trim());
        }
        if (StringUtils.isNotEmpty(incoming.getServerName()))
        {
            existing.setServerName(incoming.getServerName().trim());
        }
        if (StringUtils.isNotEmpty(incoming.getServerType()))
        {
            existing.setServerType(incoming.getServerType().trim());
        }
        if (incoming.getHostServerId() != null)
        {
            existing.setHostServerId(incoming.getHostServerId());
        }
        if (incoming.getManufacturer() != null)
        {
            existing.setManufacturer(incoming.getManufacturer());
        }
        if (incoming.getServerModel() != null)
        {
            existing.setServerModel(incoming.getServerModel());
        }
        if (incoming.getCpuModel() != null)
        {
            existing.setCpuModel(incoming.getCpuModel());
        }
        if (incoming.getCpuCores() != null)
        {
            existing.setCpuCores(incoming.getCpuCores());
        }
        if (incoming.getMemorySize() != null)
        {
            existing.setMemorySize(incoming.getMemorySize());
        }
        if (incoming.getDiskConfig() != null)
        {
            existing.setDiskConfig(incoming.getDiskConfig());
        }
        if (incoming.getOperatingSystem() != null)
        {
            existing.setOperatingSystem(incoming.getOperatingSystem());
        }
        if (incoming.getIpAddress() != null)
        {
            existing.setIpAddress(incoming.getIpAddress());
        }
        if (incoming.getManagementIp() != null)
        {
            existing.setManagementIp(incoming.getManagementIp());
        }
        if (incoming.getHostname() != null)
        {
            existing.setHostname(incoming.getHostname());
        }
        if (incoming.getRackLocation() != null)
        {
            existing.setRackLocation(incoming.getRackLocation());
        }
        if (incoming.getServerPurpose() != null)
        {
            existing.setServerPurpose(incoming.getServerPurpose());
        }
        if (StringUtils.isNotEmpty(incoming.getServiceStatus()))
        {
            existing.setServiceStatus(incoming.getServiceStatus().trim());
        }
        if (incoming.getOnlineDate() != null)
        {
            existing.setOnlineDate(incoming.getOnlineDate());
        }
        if (incoming.getWarrantyEndDate() != null)
        {
            existing.setWarrantyEndDate(incoming.getWarrantyEndDate());
        }
        if (incoming.getFormFactor() != null)
        {
            existing.setFormFactor(incoming.getFormFactor());
        }
        if (incoming.getRackUnits() != null)
        {
            existing.setRackUnits(incoming.getRackUnits());
        }
        if (incoming.getChassisNo() != null)
        {
            existing.setChassisNo(incoming.getChassisNo());
        }
        if (incoming.getCabinetAssetId() != null)
        {
            existing.setCabinetAssetId(incoming.getCabinetAssetId());
        }
        existing.setCabinetNo(incoming.getCabinetNo());
        existing.setStartU(incoming.getStartU());
        if (incoming.getBusinessSystem() != null)
        {
            existing.setBusinessSystem(incoming.getBusinessSystem());
        }
        if (incoming.getEnvType() != null)
        {
            existing.setEnvType(incoming.getEnvType());
        }
        if (incoming.getCriticalityLevel() != null)
        {
            existing.setCriticalityLevel(incoming.getCriticalityLevel());
        }
        if (incoming.getSaOwnerId() != null)
        {
            existing.setSaOwnerId(incoming.getSaOwnerId());
        }
        if (incoming.getSaOwnerName() != null)
        {
            existing.setSaOwnerName(incoming.getSaOwnerName());
        }
        if (incoming.getAppOwnerId() != null)
        {
            existing.setAppOwnerId(incoming.getAppOwnerId());
        }
        if (incoming.getAppOwnerName() != null)
        {
            existing.setAppOwnerName(incoming.getAppOwnerName());
        }
        if (incoming.getBackupOwnerName() != null)
        {
            existing.setBackupOwnerName(incoming.getBackupOwnerName());
        }
        if (incoming.getCpuSockets() != null)
        {
            existing.setCpuSockets(incoming.getCpuSockets());
        }
        if (incoming.getCpuTotalCores() != null)
        {
            existing.setCpuTotalCores(incoming.getCpuTotalCores());
        }
        if (incoming.getMemoryGb() != null)
        {
            existing.setMemoryGb(incoming.getMemoryGb());
        }
        if (incoming.getMemoryDetail() != null)
        {
            existing.setMemoryDetail(incoming.getMemoryDetail());
        }
        if (incoming.getStorageRaidConfig() != null)
        {
            existing.setStorageRaidConfig(incoming.getStorageRaidConfig());
        }
        if (incoming.getNetworkConfig() != null)
        {
            existing.setNetworkConfig(incoming.getNetworkConfig());
        }
        if (incoming.getPowerConfig() != null)
        {
            existing.setPowerConfig(incoming.getPowerConfig());
        }
        if (incoming.getBusinessIp() != null)
        {
            existing.setBusinessIp(incoming.getBusinessIp());
        }
        if (incoming.getOobMgmtIp() != null)
        {
            existing.setOobMgmtIp(incoming.getOobMgmtIp());
        }
        if (incoming.getOobMgmtUrl() != null)
        {
            existing.setOobMgmtUrl(incoming.getOobMgmtUrl());
        }
        if (incoming.getOsHypervisor() != null)
        {
            existing.setOsHypervisor(incoming.getOsHypervisor());
        }
        if (incoming.getMonitorAgentStatus() != null)
        {
            existing.setMonitorAgentStatus(incoming.getMonitorAgentStatus());
        }
        if (incoming.getWarrantyLevel() != null)
        {
            existing.setWarrantyLevel(incoming.getWarrantyLevel());
        }
        if (incoming.getKeySpareParts() != null)
        {
            existing.setKeySpareParts(incoming.getKeySpareParts());
        }
        if (incoming.getRunStatus() != null)
        {
            existing.setRunStatus(incoming.getRunStatus());
        }
        if (incoming.getRemark() != null)
        {
            existing.setRemark(incoming.getRemark());
        }
        if (incoming.getUpdateBy() != null)
        {
            existing.setUpdateBy(incoming.getUpdateBy());
        }
        return existing;
    }

    private void writeComputerHistory(AssetItComputer info, ItEquipmentLinkVO link,
            Map<String, Object> before, Map<String, Object> after, String reason)
    {
        AssetComputerConfigHistory history = new AssetComputerConfigHistory();
        if (link != null)
        {
            history.setCompanyId(link.getCompanyId() != null ? link.getCompanyId() : 0L);
            history.setFactoryId(link.getFactoryId() != null ? link.getFactoryId() : 0L);
            history.setPlantCode(link.getPlantCode() != null ? link.getPlantCode() : "");
        }
        history.setComputerId(info.getId());
        history.setChangeTime(LocalDateTime.now());
        history.setBeforeConfig(before == null ? null : snapshotSupport.toJson(before));
        history.setAfterConfig(snapshotSupport.toJson(after));
        history.setChangeReason(reason);
        history.setOperatorId(AssetAuditSupport.currentUserId());
        history.setVersion(0);
        computerConfigHistoryMapper.insert(history);
    }

    private void writeServerHistory(AssetServerInfo info,
            Map<String, Object> before, Map<String, Object> after, String reason)
    {
        AssetServerConfigHistory history = new AssetServerConfigHistory();
        history.setCompanyId(info.getCompanyId() != null ? info.getCompanyId() : 0L);
        history.setFactoryId(info.getFactoryId() != null ? info.getFactoryId() : 0L);
        history.setPlantCode(info.getPlantCode() != null ? info.getPlantCode() : "");
        history.setServerId(info.getId());
        history.setChangeTime(LocalDateTime.now());
        history.setBeforeConfig(before == null ? null : snapshotSupport.toJson(before));
        history.setAfterConfig(snapshotSupport.toJson(after));
        history.setChangeReason(reason);
        history.setOperatorId(AssetAuditSupport.currentUserId());
        history.setVersion(0);
        serverConfigHistoryMapper.insert(history);
    }

    private String firstNonEmpty(String first, String second)
    {
        return StringUtils.isNotEmpty(first) ? first : (second == null ? "" : second);
    }

    private String truncate(String value, int max)
    {
        if (value == null)
        {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    /**
     * 保存入口统一清理审计列：置空后由 strict 填充策略补当前登录态值。
     * createBy/updateBy 无 fill 注解：insert 落库为 DB 默认空串，update 不参与 SET，
     * 故这两列仅 update_by_name 与时间列有审计值。
     */
    private void sanitizeForSave(com.bory.common.core.domain.BaseEntity entity)
    {
        entity.setCreateBy(null);
        entity.setGmtCreate(null);
        entity.setUpdateBy(null);
        entity.setGmtModified(null);
    }
}
