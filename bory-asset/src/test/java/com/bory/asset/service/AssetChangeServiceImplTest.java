package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetChangeRecord;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.dto.AssetChangeDTO;
import com.bory.asset.mapper.AssetChangeRecordMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.service.impl.AssetChangeServiceImpl;
import com.bory.asset.service.impl.AssetSiteSupport;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.exception.ServiceException;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysUserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetChangeServiceImplTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AssetInfo.class);
    }

    @Test
    @DisplayName("领用：必须指定保管人，结果 IN_USE，写前后快照")
    void allocateRequiresCustodian()
    {
        AssetInfo asset = asset("IDLE");
        AtomicReference<AssetChangeRecord> record = new AtomicReference<>();
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> update = new AtomicReference<>();
        AssetChangeServiceImpl service = service(asset, record, update);

        assertThrows(ServiceException.class, () -> service.createChange(dto("ALLOCATE", null)));

        service.createChange(dto("ALLOCATE", 9001L));
        assertEquals("IN_USE", asset.getAssetStatus());
        assertEquals("张三", asset.getCustodianName());
        assertEquals("IDLE", record.get().getBeforeStatus());
        assertEquals("IN_USE", record.get().getAfterStatus());
        assertEquals("CHG-20261202-0001", record.get().getChangeNo());
        // 稀疏 update 必须写到归属/状态列与审计列（否则漏列不会影响上面基于内存对象的断言）
        String sets = update.get().getSqlSet();
        assertTrue(hasSet(sets, "asset_status"));
        assertTrue(hasSet(sets, "custodian_id"));
        assertTrue(hasSet(sets, "custodian_name"));
        assertTrue(hasSet(sets, "update_by"));
        assertTrue(hasSet(sets, "update_by_name"));
        assertTrue(hasSet(sets, "update_time"));
    }

    @Test
    @DisplayName("退库：清空保管人，结果 IDLE")
    void returnClearsCustodian()
    {
        AssetInfo asset = asset("IN_USE");
        asset.setCustodianId(9001L);
        asset.setCustodianName("张三");
        AtomicReference<AssetChangeRecord> record = new AtomicReference<>();
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> update = new AtomicReference<>();
        AssetChangeServiceImpl service = service(asset, record, update);

        service.createChange(dto("RETURN", null));

        assertEquals("IDLE", asset.getAssetStatus());
        assertNull(asset.getCustodianId());
        assertNull(record.get().getAfterCustodianName());
        // RETURN 的清空必须显式下发 custodian_id=NULL，否则旧保管人仍会落库
        assertTrue(hasSet(update.get().getSqlSet(), "custodian_id"));
    }

    @Test
    @DisplayName("已报废拒绝；状态变更与保管人不一致时拒绝")
    void guardsForScrappedAndStatusChange()
    {
        AtomicReference<AssetChangeRecord> record = new AtomicReference<>();
        ServiceException scrapped = assertThrows(ServiceException.class,
                () -> service(asset("SCRAPPED"), record, new AtomicReference<>()).createChange(dto("RETURN", null)));
        assertEquals("已报废资产不允许变更", scrapped.getMessage());

        AssetInfo idleWithCustodian = asset("IN_USE");
        idleWithCustodian.setCustodianId(9001L);
        AssetChangeDTO toIdle = dto("STATUS_CHANGE", null);
        toIdle.setAfterStatus("IDLE");
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service(idleWithCustodian, record, new AtomicReference<>()).createChange(toIdle));
        assertEquals("资产仍存在保管人，请走退库流程", conflict.getMessage());
    }

    @Test
    @DisplayName("维修中资产拒绝所有变更入口")
    void repairingRejected()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(asset("REPAIRING"), new AtomicReference<>(), new AtomicReference<>())
                        .createChange(dto("RETURN", null)));
        assertEquals("维修中的资产不允许变更，请先完结维修工单", ex.getMessage());
    }

    @Test
    @DisplayName("调拨：部门/区域至少一个变化，保管人不得更换，结果保持 IN_USE")
    void transferGuardsAndAppliesDept()
    {
        AssetInfo asset = asset("IN_USE");
        asset.setCustodianId(9001L);
        asset.setCustodianName("张三");
        asset.setDeptId(100L);
        AtomicReference<AssetChangeRecord> record = new AtomicReference<>();
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> update = new AtomicReference<>();
        AssetChangeServiceImpl service = service(asset, record, update);

        ServiceException noChange = assertThrows(ServiceException.class,
                () -> service.createChange(dto("TRANSFER", null)));
        assertEquals("调拨至少需要变更部门或存放地点", noChange.getMessage());

        AssetChangeDTO custodianChanged = dto("TRANSFER", 9002L);
        custodianChanged.setAfterDeptId(101L);
        ServiceException custodian = assertThrows(ServiceException.class,
                () -> service.createChange(custodianChanged));
        assertEquals("调拨不允许更换保管人，请使用领用", custodian.getMessage());

        AssetChangeDTO transfer = dto("TRANSFER", null);
        transfer.setAfterDeptId(101L);
        service.createChange(transfer);
        assertEquals("生产部", asset.getDeptName());
        assertEquals("IN_USE", asset.getAssetStatus());
        assertTrue(hasSet(update.get().getSqlSet(), "dept_id"));
        assertTrue(hasSet(update.get().getSqlSet(), "dept_name"));
    }

    @Test
    @DisplayName("地点未变时跳过用途校验；地点变化时按大类白名单校验")
    void transferSiteValidationOnlyOnChange()
    {
        AssetInfo asset = asset("IN_USE");
        asset.setCustodianId(9001L);
        asset.setCustodianName("张三");
        asset.setAssetCategory("COMPUTER");
        asset.setSiteId(5L);
        AtomicReference<LambdaUpdateWrapper<AssetInfo>> update = new AtomicReference<>();
        AssetChangeServiceImpl service = service(asset, new AtomicReference<>(), update,
                siteMapper(site(5L, "生产车间", "PRODUCTION"),
                        site(6L, "办公区", "OFFICE"),
                        site(7L, "二车间", "PRODUCTION")));

        // 只换部门、不动地点：存量资产落在白名单外也不该被卡
        AssetChangeDTO deptOnly = dto("TRANSFER", null);
        deptOnly.setAfterDeptId(101L);
        service.createChange(deptOnly);
        assertEquals(5L, asset.getSiteId());

        // 目标地点与当前相同视为未变化：即便同时换了部门，也不触发用途校验
        AssetChangeDTO sameSite = dto("TRANSFER", null);
        sameSite.setAfterDeptId(102L);
        sameSite.setAfterSiteId(5L);
        service.createChange(sameSite);
        assertEquals(5L, asset.getSiteId());

        // 换到办公区：COMPUTER 允许
        AssetChangeDTO toOffice = dto("TRANSFER", null);
        toOffice.setAfterSiteId(6L);
        service.createChange(toOffice);
        assertEquals(6L, asset.getSiteId());

        // 换到生产车间：COMPUTER 不在白名单，必须拒绝
        AssetChangeDTO toProduction = dto("TRANSFER", null);
        toProduction.setAfterSiteId(7L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createChange(toProduction));
        assertTrue(ex.getMessage().contains("电脑类资产"));
    }

    private static AssetChangeDTO dto(String type, Long afterCustodianId)
    {
        AssetChangeDTO dto = new AssetChangeDTO();
        dto.setAssetId(1L);
        dto.setChangeType(type);
        dto.setAfterCustodianId(afterCustodianId);
        dto.setChangeReason("测试变更");
        return dto;
    }

    private static AssetInfo asset(String status)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(1L);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-0001");
        asset.setAssetName("注塑机");
        asset.setAssetStatus(status);
        return asset;
    }

    private static AssetChangeServiceImpl service(AssetInfo asset, AtomicReference<AssetChangeRecord> inserted,
            AtomicReference<LambdaUpdateWrapper<AssetInfo>> updated)
    {
        return service(asset, inserted, updated, AssetTestSupport.unused(SiteMapper.class));
    }

    private static AssetChangeServiceImpl service(AssetInfo asset, AtomicReference<AssetChangeRecord> inserted,
            AtomicReference<LambdaUpdateWrapper<AssetInfo>> updated, SiteMapper siteMapper)
    {
        AssetChangeServiceImpl service = new AssetChangeServiceImpl();
        AssetTestSupport.inject(service, AssetChangeServiceImpl.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (methodName, args) -> {
                    if ("selectByIdForUpdate".equals(methodName))
                    {
                        return asset;
                    }
                    if ("update".equals(methodName))
                    {
                        // 稀疏更新：捕获 wrapper 以便断言实际下发的列集合，不整行回写
                        @SuppressWarnings("unchecked")
                        LambdaUpdateWrapper<AssetInfo> wrapper = (LambdaUpdateWrapper<AssetInfo>) args[1];
                        updated.set(wrapper);
                        return 1;
                    }
                    throw new UnsupportedOperationException(methodName);
                }));
        AssetTestSupport.inject(service, AssetChangeServiceImpl.class, "changeRecordMapper",
                AssetTestSupport.proxy(AssetChangeRecordMapper.class, (methodName, args) -> {
                    inserted.set((AssetChangeRecord) args[0]);
                    ((AssetChangeRecord) args[0]).setId(200L);
                    return 1;
                }));
        AssetSiteSupport siteSupport = new AssetSiteSupport();
        AssetTestSupport.inject(siteSupport, AssetSiteSupport.class, "siteMapper", siteMapper);
        AssetTestSupport.inject(service, AssetChangeServiceImpl.class, "siteSupport", siteSupport);
        AssetTestSupport.inject(service, AssetChangeServiceImpl.class, "deptService",
                AssetTestSupport.proxy(ISysDeptService.class, (methodName, args) -> {
                    SysDept dept = new SysDept();
                    dept.setDeptId((Long) args[0]);
                    dept.setDeptName("生产部");
                    return dept;
                }));
        AssetTestSupport.inject(service, AssetChangeServiceImpl.class, "userService",
                AssetTestSupport.proxy(ISysUserService.class, (methodName, args) -> {
                    com.bory.common.core.domain.entity.SysUser user = new com.bory.common.core.domain.entity.SysUser();
                    user.setUserId((Long) args[0]);
                    user.setUserName("zhangsan");
                    user.setCnName("张三");
                    return user;
                }));
        AssetTestSupport.inject(service, AssetChangeServiceImpl.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (methodName, args) -> "CHG-20261202-0001"));
        return service;
    }

    private static SiteMapper siteMapper(Site... sites)
    {
        return AssetTestSupport.proxy(SiteMapper.class, (methodName, args) -> {
            if (!"selectById".equals(methodName))
            {
                throw new UnsupportedOperationException(methodName);
            }
            Long id = (Long) args[0];
            for (Site site : sites)
            {
                if (site.getId().equals(id))
                {
                    return site;
                }
            }
            return null;
        });
    }

    private static Site site(Long id, String siteName, String usage)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(siteName);
        site.setPrimaryUsage(usage);
        site.setStatus("ENABLED");
        return site;
    }

    /** "column=#{...}" 形式的 set 片段按列名前缀匹配（逗号前导避免 update_by 误匹配 update_by_name） */
    private static boolean hasSet(String sqlSet, String column)
    {
        return sqlSet != null && ("," + sqlSet).contains("," + column + "=");
    }
}
