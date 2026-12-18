package com.bory.gad.asset.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.AssetItComputer;
import com.bory.gad.asset.domain.AssetItPortable;
import com.bory.gad.asset.domain.AssetServerInfo;
import com.bory.gad.asset.domain.vo.ItArchiveComputerVO;
import com.bory.gad.asset.domain.vo.ItArchiveImportResultVO;
import com.bory.gad.asset.domain.vo.ItArchivePortableVO;
import com.bory.gad.asset.domain.vo.ItArchiveServerVO;
import com.bory.gad.asset.domain.vo.ItEquipmentLinkVO;
import com.bory.gad.asset.domain.vo.ItImportCandidateVO;
import com.bory.gad.asset.mapper.AssetEquipmentLinkMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.mapper.AssetItArchiveMapper;
import com.bory.gad.asset.mapper.AssetItComputerMapper;
import com.bory.gad.asset.mapper.AssetItPortableMapper;
import com.bory.gad.asset.mapper.AssetServerInfoMapper;
import com.bory.gad.asset.service.IAssetItArchiveService;
import com.bory.gad.asset.service.impl.support.AssetDeviceCodeSupport;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * IT 档案（电脑/服务器/便携设备）引入式维护服务实现。
 * <p>
 * 引入为「草稿登记」语义：电脑/服务器 hostname 以资产名称占位（截断到列宽），
 * NOT NULL 且无默认值的字段置空串；便携设备必填字段均有 DB 默认值（LAPTOP/LONG_TERM/
 * UNENROLLED/UNKNOWN/0），仅关联资产即可；列表行由前端按空值标记「待完善」，
 * 编辑保存时走既有校验补全。唯一键冲突（并发重复引入）降级为跳过，不拖垮整批。
 * </p>
 *
 * @author bory
 * @date 2026-12-07
 */
@Service
public class AssetItArchiveServiceImpl implements IAssetItArchiveService
{
    private static final Logger log = LoggerFactory.getLogger(AssetItArchiveServiceImpl.class);
    private static final String IT_TYPE_COMPUTER = "COMPUTER";
    private static final String IT_TYPE_SERVER = "SERVER";
    private static final String IT_TYPE_PORTABLE = "PORTABLE";

    /** 档案类型白名单（电脑/服务器/便携设备） */
    private static final Set<String> IT_TYPES = Set.of(IT_TYPE_COMPUTER, IT_TYPE_SERVER, IT_TYPE_PORTABLE);

    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** 与 08 DDL hostname 列宽一致 */
    private static final int COMPUTER_HOSTNAME_MAX = 64;
    private static final int SERVER_HOSTNAME_MAX = 128;

    /** 引入草稿的默认机架高度（服务器） */
    private static final int SERVER_DEFAULT_RACK_UNITS = 2;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetItComputerMapper computerMapper;

    @Autowired
    private AssetServerInfoMapper serverMapper;

    @Autowired
    private AssetItPortableMapper portableMapper;

    @Autowired
    private AssetEquipmentLinkMapper equipmentLinkMapper;

    @Autowired
    private AssetItArchiveMapper archiveMapper;

    @Autowired
    private AssetDeviceCodeSupport deviceCodeSupport;

    @Override
    public List<ItImportCandidateVO> listImportCandidates(String itType, String keyword)
    {
        validateItType(itType);
        return archiveMapper.selectImportCandidates(itType, escapeLike(keyword));
    }

    @Override
    @Transactional
    public ItArchiveImportResultVO importAssets(String itType, List<Long> assetIds)
    {
        validateItType(itType);
        if (assetIds == null || assetIds.isEmpty())
        {
            throw new ServiceException("请选择要引入的资产");
        }
        ItArchiveImportResultVO result = new ItArchiveImportResultVO();
        List<ItArchiveImportResultVO.SkipItem> skipped = new ArrayList<>();
        int success = 0;
        for (Long assetId : assetIds)
        {
            AssetInfo asset = assetId == null ? null : assetInfoMapper.selectById(assetId);
            if (asset == null)
            {
                skipped.add(skip(assetId, null, null, "资产不存在"));
                continue;
            }
            String categoryError = categoryMismatchReason(itType, asset);
            if (categoryError != null)
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), categoryError));
                continue;
            }
            if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
            {
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "资产已报废"));
                continue;
            }
            try
            {
                if (IT_TYPE_COMPUTER.equals(itType))
                {
                    Long exists = computerMapper.selectCount(new LambdaQueryWrapper<AssetItComputer>()
                            .eq(AssetItComputer::getAssetId, assetId));
                    if (exists != null && exists > 0)
                    {
                        skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "已引入电脑档案"));
                        continue;
                    }
                    computerMapper.insert(buildComputerDraft(asset));
                }
                else if (IT_TYPE_PORTABLE.equals(itType))
                {
                    Long exists = portableMapper.selectCount(new LambdaQueryWrapper<AssetItPortable>()
                            .eq(AssetItPortable::getAssetId, assetId));
                    if (exists != null && exists > 0)
                    {
                        skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "已引入便携设备档案"));
                        continue;
                    }
                    portableMapper.insert(buildPortableDraft(asset));
                }
                else
                {
                    Long exists = serverMapper.selectCount(new LambdaQueryWrapper<AssetServerInfo>()
                            .eq(AssetServerInfo::getAssetId, assetId));
                    if (exists != null && exists > 0)
                    {
                        skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), "已引入服务器档案"));
                        continue;
                    }
                    serverMapper.insert(buildServerDraft(asset));
                }
                success++;
            }
            catch (DuplicateKeyException e)
            {
                // 并发重复引入降级为跳过（uk_*_asset_active 唯一键）；
                // MySQL 语句级错误不会污染事务，其余行继续引入
                log.warn("IT档案归档并发重复引入降级跳过: assetId={}, assetCode={}, itType={}",
                        assetId, asset.getAssetCode(), itType, e);
                skipped.add(skip(assetId, asset.getAssetCode(), asset.getAssetName(), importedReason(itType)));
            }
        }
        result.setSuccessCount(success);
        result.setSkipCount(skipped.size());
        result.setSkipped(skipped);
        return result;
    }

    @Override
    public IPage<ItArchiveComputerVO> pageComputers(Page<ItArchiveComputerVO> page, String keyword)
    {
        return archiveMapper.selectComputerArchivePage(page, escapeLike(keyword));
    }

    @Override
    public IPage<ItArchiveServerVO> pageServers(Page<ItArchiveServerVO> page, String keyword)
    {
        return archiveMapper.selectServerArchivePage(page, escapeLike(keyword));
    }

    @Override
    public IPage<ItArchivePortableVO> pagePortables(Page<ItArchivePortableVO> page, String keyword)
    {
        return archiveMapper.selectPortableArchivePage(page, escapeLike(keyword));
    }

    private void validateItType(String itType)
    {
        if (!IT_TYPES.contains(itType))
        {
            throw new ServiceException("不支持的档案类型：" + itType);
        }
    }

    /** 便携式计算机（笔记本）归属便携设备扩展，不纳入电脑档案 */
    private boolean isPortableComputer(AssetInfo asset)
    {
        return asset.getCategoryName() != null && asset.getCategoryName().contains("便携");
    }

    /**
     * 分类口径校验：便携档案纳入便携式计算机（COMPUTER 大类下含「便携」），
     * 电脑档案排除便携式计算机；返回 null 表示符合。
     */
    private String categoryMismatchReason(String itType, AssetInfo asset)
    {
        boolean portable = isPortableComputer(asset);
        if (IT_TYPE_PORTABLE.equals(itType))
        {
            return IT_TYPE_COMPUTER.equals(asset.getAssetCategory()) && portable
                    ? null : "资产分类不是便携式计算机";
        }
        if (!itType.equals(asset.getAssetCategory()))
        {
            return IT_TYPE_COMPUTER.equals(itType) ? "资产大类不是电脑设备" : "资产大类不是服务器";
        }
        if (IT_TYPE_COMPUTER.equals(itType) && portable)
        {
            return "便携式计算机（笔记本）不纳入电脑档案，请走便携设备档案";
        }
        return null;
    }

    /** 重复引入的跳过原因（按档案类型） */
    private String importedReason(String itType)
    {
        if (IT_TYPE_COMPUTER.equals(itType))
        {
            return "已引入电脑档案";
        }
        return IT_TYPE_PORTABLE.equals(itType) ? "已引入便携设备档案" : "已引入服务器档案";
    }

    /** 便携引入草稿：必填字段均有 DB 默认值（LAPTOP/LONG_TERM/UNENROLLED/UNKNOWN/0），仅关联资产与设备身份 */
    private AssetItPortable buildPortableDraft(AssetInfo asset)
    {
        AssetItPortable draft = new AssetItPortable();
        draft.setAssetId(asset.getId());
        draft.setDeviceCode(deviceCodeSupport.next());
        draft.setEquipmentId(equipmentIdOf(asset.getId()));
        return draft;
    }

    /** 电脑引入草稿：hostname 以资产名称占位，必填无默认字段置空串待编辑补全 */
    private AssetItComputer buildComputerDraft(AssetInfo asset)
    {
        AssetItComputer draft = new AssetItComputer();
        draft.setAssetId(asset.getId());
        draft.setDeviceCode(deviceCodeSupport.next());
        draft.setEquipmentId(equipmentIdOf(asset.getId()));
        draft.setHostname(truncate(asset.getAssetName(), COMPUTER_HOSTNAME_MAX));
        draft.setCpuModel("");
        return draft;
    }

    /**
     * 服务器引入草稿（asset_server_info 为档案主体）：
     * 编号/名称/组织取统一设备身份（无身份回落资产/默认值），hostname 以资产名称占位，
     * 必填无默认字段置空串待编辑补全。
     */
    private AssetServerInfo buildServerDraft(AssetInfo asset)
    {
        ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(asset.getId());
        AssetServerInfo draft = new AssetServerInfo();
        draft.setAssetId(asset.getId());
        draft.setDeviceCode(deviceCodeSupport.next());
        draft.setEquipmentId(link == null ? null : link.getEquipmentId());
        draft.setCompanyId(link != null && link.getCompanyId() != null ? link.getCompanyId() : 0L);
        draft.setFactoryId(link != null && link.getFactoryId() != null ? link.getFactoryId() : 0L);
        draft.setPlantCode(link != null && link.getPlantCode() != null ? link.getPlantCode() : "");
        draft.setServerCode(truncate(
                firstNonEmpty(link == null ? null : link.getEquipmentCode(), asset.getAssetCode()), 64));
        draft.setServerName(truncate(
                firstNonEmpty(link == null ? null : link.getEquipmentName(), asset.getAssetName()), 128));
        draft.setServerType("PHYSICAL");
        draft.setServiceStatus("RUNNING");
        draft.setHostname(truncate(asset.getAssetName(), SERVER_HOSTNAME_MAX));
        draft.setCabinetNo("");
        draft.setStartU(1);
        draft.setRackUnits(SERVER_DEFAULT_RACK_UNITS);
        draft.setEndU(1 + SERVER_DEFAULT_RACK_UNITS - 1);
        draft.setBusinessSystem("");
        draft.setSaOwnerName("");
        draft.setCpuModel("");
        draft.setStorageRaidConfig("");
        return draft;
    }

    private Long equipmentIdOf(Long assetId)
    {
        ItEquipmentLinkVO link = equipmentLinkMapper.selectByAssetId(assetId);
        return link == null ? null : link.getEquipmentId();
    }

    private String firstNonEmpty(String first, String second)
    {
        return StringUtils.isNotEmpty(first) ? first : (second == null ? "" : second);
    }

    private ItArchiveImportResultVO.SkipItem skip(Long assetId, String assetCode, String assetName, String reason)
    {
        return new ItArchiveImportResultVO.SkipItem(assetId, assetCode, assetName, reason);
    }

    private String truncate(String value, int max)
    {
        if (value == null)
        {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private String escapeLike(String keyword)
    {
        if (keyword == null)
        {
            return null;
        }
        String trimmed = keyword.trim();
        if (StringUtils.isEmpty(trimmed))
        {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
