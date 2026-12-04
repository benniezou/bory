package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetChangeRecord;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.AssetScrapRecord;
import com.bory.asset.domain.dto.AssetScrapDTO;
import com.bory.asset.mapper.AssetChangeRecordMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.mapper.AssetScrapRecordMapper;
import com.bory.asset.service.impl.AssetScrapServiceImpl;
import com.bory.asset.service.impl.AssetSiteSupport;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.exception.ServiceException;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetScrapServiceImplTest
{
    private static final AtomicReference<AssetScrapRecord> SAVED = new AtomicReference<>();

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInfo.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetRepairRecord.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetScrapRecord.class);
    }

    @Test
    @DisplayName("已报废资产拒绝重复办理")
    void scrappedRejected()
    {
        AssetInfo asset = asset("SCRAPPED", null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(asset, List.of(), new AtomicReference<>(), new AtomicInteger(), new AtomicReference<>())
                        .createScrap(dto()));
        assertEquals("资产已报废，不允许重复办理", ex.getMessage());
    }

    @Test
    @DisplayName("存在未完结维修单时拒绝报废")
    void openRepairBlocksScrap()
    {
        AssetRepairRecord open = new AssetRepairRecord();
        open.setId(9L);
        open.setRepairStatus("PENDING");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(asset("REPAIRING", null), List.of(open), new AtomicReference<>(), new AtomicInteger(),
                        new AtomicReference<>())
                        .createScrap(dto()));
        assertEquals("存在未完结维修单，请先完结或置为无法修复", ex.getMessage());
    }

    @Test
    @DisplayName("报废成功：净值快照、默认 APPROVED、资产终态 SCRAPPED")
    void scrapSnapshotsNetValue()
    {
        AssetInfo asset = asset("IN_USE", null);
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        service(asset, List.of(), assetUpdate, new AtomicInteger(), new AtomicReference<>()).createScrap(dto());

        AssetScrapRecord record = SAVED.get();
        assertEquals(0, new BigDecimal("7000.00").compareTo(record.getNetValueAtScrap()));
        assertEquals("APPROVED", record.getApprovalStatus());
        assertEquals("SCR-20261202-0001", record.getScrapNo());
        assertEquals("SCRAPPED", asset.getAssetStatus());

        String sets = assetUpdate.get().getSqlSet();
        assertTrue(hasSet(sets, "asset_status"));
        assertTrue(hasSet(sets, "update_by"));
        assertTrue(hasSet(sets, "update_by_name"));
        assertTrue(hasSet(sets, "update_time"));
    }

    @Test
    @DisplayName("报废单补齐默认值：报废日期默认当天、残值收入默认 0、公司固定 1")
    void scrapDefaultsFilled()
    {
        AssetInfo asset = asset("IDLE", null);
        AssetScrapDTO dto = dto();
        dto.setScrapDate(null);
        dto.setSalvageIncome(null);
        service(asset, List.of(), new AtomicReference<>(), new AtomicInteger(), new AtomicReference<>())
                .createScrap(dto);

        AssetScrapRecord record = SAVED.get();
        assertEquals(LocalDate.now(), record.getScrapDate());
        assertEquals(0, BigDecimal.ZERO.compareTo(record.getSalvageIncome()));
        assertEquals(1L, record.getCompanyId().longValue());
        assertEquals(1L, record.getAssetId().longValue());
        assertEquals("AST-0001", record.getAssetCode());
        assertEquals("注塑机", record.getAssetName());
        assertNotNull(record.getId());
    }

    @Test
    @DisplayName("入参校验前置：报废原因为空或残值收入为负时不发号、不锁行")
    void invalidInputRejectedBeforeNumbering()
    {
        AssetInfo asset = asset("IN_USE", null);
        AtomicInteger codeCalls = new AtomicInteger();

        AssetScrapDTO blankReason = dto();
        blankReason.setScrapReason("   ");
        ServiceException reasonEx = assertThrows(ServiceException.class,
                () -> service(asset, List.of(), new AtomicReference<>(), codeCalls, new AtomicReference<>())
                        .createScrap(blankReason));
        assertEquals("报废原因不能为空", reasonEx.getMessage());

        AssetScrapDTO negativeIncome = dto();
        negativeIncome.setSalvageIncome(new BigDecimal("-1.00"));
        ServiceException incomeEx = assertThrows(ServiceException.class,
                () -> service(asset, List.of(), new AtomicReference<>(), codeCalls, new AtomicReference<>())
                        .createScrap(negativeIncome));
        assertEquals("残值收入不能为负数", incomeEx.getMessage());

        assertEquals(0, codeCalls.get());
    }

    @Test
    @DisplayName("带处置仓库报废：写 RETURN 变更单并把资产迁到处置区")
    void scrapWithDisposalWritesReturnChange()
    {
        AssetInfo asset = asset("IN_USE", 1L);
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        AtomicReference<AssetChangeRecord> changeSaved = new AtomicReference<>();
        AtomicInteger codeCalls = new AtomicInteger();
        service(asset, List.of(), assetUpdate, codeCalls, changeSaved,
                site(1L, "PRODUCTION", "/0/1/"), site(5L, "WAREHOUSE", "/0/5/"),
                site(6L, "WAREHOUSE", "/0/5/6/"))
                .createScrap(disposalDto(6L));

        // 报废单号 + 变更单号各取一次，不得多发/少发
        assertEquals(2, codeCalls.get());

        AssetScrapRecord record = SAVED.get();
        assertEquals(6L, record.getDisposalSiteId().longValue());
        assertEquals("成品仓/废品区", record.getDisposalSiteName());

        AssetChangeRecord change = changeSaved.get();
        assertNotNull(change);
        assertEquals("RETURN", change.getChangeType());
        assertEquals(1L, change.getBeforeSiteId().longValue());
        assertEquals("A车间", change.getBeforeSiteName());
        assertEquals(6L, change.getAfterSiteId().longValue());
        assertEquals("成品仓/废品区", change.getAfterSiteName());
        assertEquals("IN_USE", change.getBeforeStatus());
        assertEquals("SCRAPPED", change.getAfterStatus());
        // 报废不解除保管人，after 快照沿用原值
        assertEquals(30L, change.getAfterCustodianId().longValue());
        assertEquals("报废处置移库：SCR-20261202-0001", change.getChangeReason());
        assertEquals("CHG-20261202-0001", change.getChangeNo());

        String sets = assetUpdate.get().getSqlSet();
        assertTrue(hasSet(sets, "asset_status"));
        assertTrue(hasSet(sets, "site_id"));
        assertTrue(hasSet(sets, "site_name"));
    }

    @Test
    @DisplayName("未传处置地点：保持 V1 行为，不写变更单、不动地点")
    void scrapWithoutDisposalKeepsLegacy()
    {
        AssetInfo asset = asset("IN_USE", 1L);
        AtomicReference<AssetChangeRecord> changeSaved = new AtomicReference<>();
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        service(asset, List.of(), assetUpdate, new AtomicInteger(), changeSaved,
                site(1L, "PRODUCTION", "/0/1/")).createScrap(dto());

        assertNull(SAVED.get().getDisposalSiteId());
        assertNull(SAVED.get().getDisposalSiteName());
        assertNull(changeSaved.get());
        String sets = assetUpdate.get().getSqlSet();
        assertTrue(hasSet(sets, "asset_status"));
        assertFalse(hasSet(sets, "site_id"));
        assertFalse(hasSet(sets, "site_name"));
    }

    @Test
    @DisplayName("处置地点与当前地点相同：不写变更单，报废单仍记去向")
    void sameDisposalSiteSkipsChange()
    {
        AssetInfo asset = asset("IN_USE", 5L);
        asset.setSiteName("成品仓");
        AtomicReference<AssetChangeRecord> changeSaved = new AtomicReference<>();
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate = new AtomicReference<>();
        service(asset, List.of(), assetUpdate, new AtomicInteger(), changeSaved,
                site(5L, "WAREHOUSE", "/0/5/")).createScrap(disposalDto(5L));

        assertNull(changeSaved.get());
        assertEquals(5L, SAVED.get().getDisposalSiteId().longValue());
        assertEquals("成品仓", SAVED.get().getDisposalSiteName());
        String sets = assetUpdate.get().getSqlSet();
        assertTrue(hasSet(sets, "asset_status"));
        assertFalse(hasSet(sets, "site_id"));
    }

    @Test
    @DisplayName("处置地点必须是仓库：车间节点被拒绝且不耗报废单号")
    void disposalMustBeWarehouse()
    {
        AtomicInteger codeCalls = new AtomicInteger();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(asset("IN_USE", 5L), List.of(), new AtomicReference<>(), codeCalls,
                        new AtomicReference<>(), site(1L, "PRODUCTION", "/0/1/"))
                        .createScrap(disposalDto(1L)));
        assertTrue(ex.getMessage().contains("不是仓库"));
        assertEquals(0, codeCalls.get());
    }

    private static boolean hasSet(String sqlSet, String column)
    {
        return ("," + sqlSet).contains("," + column + "=");
    }

    private static AssetScrapDTO dto()
    {
        AssetScrapDTO dto = new AssetScrapDTO();
        dto.setAssetId(1L);
        dto.setScrapReason("主轴断裂无修复价值");
        dto.setSalvageIncome(new BigDecimal("300.00"));
        return dto;
    }

    private static AssetScrapDTO disposalDto(Long disposalSiteId)
    {
        AssetScrapDTO dto = dto();
        dto.setDisposalSiteId(disposalSiteId);
        return dto;
    }

    private static AssetInfo asset(String status, Long siteId)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(1L);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-0001");
        asset.setAssetName("注塑机");
        asset.setAssetStatus(status);
        asset.setNetValue(new BigDecimal("7000.00"));
        asset.setSiteId(siteId);
        asset.setSiteName(siteId == null ? null : "A车间");
        asset.setDeptId(20L);
        asset.setDeptName("生产部");
        asset.setCustodianId(30L);
        asset.setCustodianName("张三");
        return asset;
    }

    private static Site site(Long id, String usage, String nodePath)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(switch (id.intValue())
        {
            case 1 -> "A车间";
            case 5 -> "成品仓";
            case 6 -> "废品区";
            default -> "节点" + id;
        });
        site.setPrimaryUsage(usage);
        site.setStatus("ENABLED");
        site.setNodePath(nodePath);
        return site;
    }

    private static AssetScrapServiceImpl service(AssetInfo asset, List<AssetRepairRecord> open,
            AtomicReference<LambdaUpdateWrapper<AssetInfo>> assetUpdate, AtomicInteger codeCalls,
            AtomicReference<AssetChangeRecord> changeSaved, Site... sites)
    {
        SAVED.set(null);
        changeSaved.set(null);
        AssetScrapServiceImpl service = new AssetScrapServiceImpl();
        AssetTestSupport.inject(service, AssetScrapServiceImpl.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (m, a) -> {
                    switch (m)
                    {
                        case "selectByIdForUpdate":
                            return asset;
                        case "update":
                            @SuppressWarnings("unchecked")
                            LambdaUpdateWrapper<AssetInfo> wrapper = (LambdaUpdateWrapper<AssetInfo>) a[1];
                            assetUpdate.set(wrapper);
                            return 1;
                        default:
                            throw new UnsupportedOperationException(m);
                    }
                }));
        AssetTestSupport.inject(service, AssetScrapServiceImpl.class, "repairMapper",
                AssetTestSupport.proxy(AssetRepairRecordMapper.class, (m, a) -> {
                    if ("selectList".equals(m))
                    {
                        return open;
                    }
                    throw new UnsupportedOperationException(m);
                }));
        AssetTestSupport.inject(service, AssetScrapServiceImpl.class, "scrapMapper",
                AssetTestSupport.proxy(AssetScrapRecordMapper.class, (m, a) -> {
                    if (!"insert".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    AssetScrapRecord record = (AssetScrapRecord) a[0];
                    record.setId(800L);
                    SAVED.set(record);
                    return 1;
                }));
        AssetTestSupport.inject(service, AssetScrapServiceImpl.class, "changeRecordMapper",
                AssetTestSupport.proxy(AssetChangeRecordMapper.class, (m, a) -> {
                    if (!"insert".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    AssetChangeRecord change = (AssetChangeRecord) a[0];
                    change.setId(900L);
                    changeSaved.set(change);
                    return 1;
                }));
        // AssetSiteSupport 是具体类，无法动态代理：用真实实例 + 注入 siteMapper 替身
        AssetSiteSupport siteSupport = new AssetSiteSupport();
        AssetTestSupport.inject(siteSupport, AssetSiteSupport.class, "siteMapper",
                AssetTestSupport.proxy(SiteMapper.class, (m, a) -> {
                    if (!"selectById".equals(m))
                    {
                        throw new UnsupportedOperationException(m);
                    }
                    Long id = (Long) a[0];
                    for (Site site : sites)
                    {
                        if (site.getId().equals(id))
                        {
                            return site;
                        }
                    }
                    return null;
                }));
        AssetTestSupport.inject(service, AssetScrapServiceImpl.class, "siteSupport", siteSupport);
        AssetTestSupport.inject(service, AssetScrapServiceImpl.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (m, a) -> {
                    codeCalls.incrementAndGet();
                    // ruleCode 不同发不同前缀，校验变更单与报废单各自独立取号
                    return "ASSET_CHANGE".equals(a[0]) ? "CHG-20261202-0001" : "SCR-20261202-0001";
                }));
        return service;
    }
}
