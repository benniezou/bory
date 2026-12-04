package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.asset.domain.AssetCameraInfo;
import com.bory.asset.domain.AssetChangeRecord;
import com.bory.asset.domain.AssetComputerInfo;
import com.bory.asset.domain.AssetDepreciationDetail;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetEquipmentProductRelation;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetPurchaseRelation;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.AssetScrapRecord;
import com.bory.asset.domain.AssetServerInfo;
import com.bory.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.asset.mapper.AssetCameraInfoMapper;
import com.bory.asset.mapper.AssetChangeRecordMapper;
import com.bory.asset.mapper.AssetComputerInfoMapper;
import com.bory.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.asset.mapper.AssetEquipmentProductRelationMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetInspectionRecordMapper;
import com.bory.asset.mapper.AssetPurchaseRelationMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.mapper.AssetScrapRecordMapper;
import com.bory.asset.mapper.AssetServerInfoMapper;
import com.bory.asset.service.impl.AssetInfoServiceImpl;
import com.bory.asset.service.impl.AssetSiteSupport;
import com.bory.asset.support.AssetTestSupport;
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.material.mapper.MaterialMapper;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysUserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetInfoServiceImplTest
{
    /**
     * Lambda 缓存预热：主档编辑/删除守卫会同时构造 5 张台账与 6 张扩展表的 LambdaQueryWrapper，
     * 未预热的实体会在运行期抛「can not find lambda cache」，所以这里一次初始化全部涉及的实体。
     */
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        for (Class<?> type : List.of(
                AssetInfo.class,
                AssetChangeRecord.class, AssetInspectionRecord.class, AssetRepairRecord.class,
                AssetDepreciationDetail.class, AssetScrapRecord.class,
                AssetEquipmentInfo.class, AssetEquipmentProductRelation.class, AssetPurchaseRelation.class,
                AssetComputerInfo.class, AssetServerInfo.class, AssetCameraInfo.class))
        {
            TableInfoHelper.initTableInfo(assistant, type);
        }
    }

    @Test
    @DisplayName("建档：净残值按率计算，累计折旧为0，净值等于原值，无保管人为IDLE")
    void createComputesMoneyAndStatus()
    {
        AtomicReference<AssetInfo> saved = new AtomicReference<>();
        AssetInfoServiceImpl service = service(saved, BigDecimal.ZERO);

        AssetInfoSaveDTO dto = baseDto();
        service.insertAsset(dto);

        assertEquals(new BigDecimal("5000.00"), saved.get().getResidualValue());
        assertEquals(0, saved.get().getAccumulatedDepreciation().compareTo(BigDecimal.ZERO));
        assertEquals(0, saved.get().getNetValue().compareTo(new BigDecimal("100000.00")));
        assertEquals("IDLE", saved.get().getAssetStatus());
        assertEquals("AST-20261202-0001", saved.get().getAssetCode());
        assertEquals(1L, saved.get().getCompanyId().longValue());
    }

    @Test
    @DisplayName("建档：带保管人则IN_USE，分类与扩展不匹配则拒绝")
    void createStatusAndExtensionGuard()
    {
        AtomicReference<AssetInfo> saved = new AtomicReference<>();
        AssetInfoServiceImpl service = service(saved, BigDecimal.ZERO);

        AssetInfoSaveDTO withCustodian = baseDto();
        withCustodian.setCustodianId(9001L);
        service.insertAsset(withCustodian);
        assertEquals("IN_USE", saved.get().getAssetStatus());

        AssetInfoSaveDTO mismatch = baseDto();
        mismatch.setEquipment(new AssetEquipmentInfo());
        mismatch.getEquipment().setEquipmentType("CNC");
        AssetInfoSaveDTO wrong = baseDto();
        wrong.setAssetCategory("GENERAL");
        wrong.setEquipment(mismatch.getEquipment());
        assertThrows(ServiceException.class, () -> service.insertAsset(wrong));
    }

    @Test
    @DisplayName("编辑：已计提折旧后财务字段锁死；归属字段必须走变更单")
    void updateAppliesFinanceAndOwnershipLocks()
    {
        AssetInfo existing = asset(1L, "STRAIGHT_LINE");
        existing.setAccumulatedDepreciation(new BigDecimal("100.00"));
        AssetInfoServiceImpl service = serviceWithExisting(existing, 1L);

        AssetInfoSaveDTO finance = baseDto();
        finance.setId(1L);
        finance.setAssetCode(existing.getAssetCode());
        finance.setAssetCategory(existing.getAssetCategory());
        finance.setOriginalValue(new BigDecimal("120000.00"));
        ServiceException financeEx = assertThrows(ServiceException.class, () -> service.updateAsset(finance));
        assertTrue(financeEx.getMessage().contains("财务字段"));

        AssetInfoSaveDTO owner = baseDto();
        owner.setId(1L);
        owner.setAssetCode(existing.getAssetCode());
        owner.setAssetCategory(existing.getAssetCategory());
        owner.setCustodianId(9002L);
        ServiceException ownerEx = assertThrows(ServiceException.class, () -> service.updateAsset(owner));
        assertTrue(ownerEx.getMessage().contains("变更单"));
    }

    @Test
    @DisplayName("建档：部门/保管人/区域快照由服务端回填")
    void createFillsOwnershipSnapshots()
    {
        AtomicReference<AssetInfo> saved = new AtomicReference<>();
        AssetInfoServiceImpl service = service(saved, BigDecimal.ZERO);

        AssetInfoSaveDTO dto = baseDto();
        dto.setDeptId(101L);
        dto.setCustodianId(9001L);
        dto.setSiteId(55L);
        service.insertAsset(dto);

        assertEquals(101L, saved.get().getDeptId().longValue());
        assertEquals("生产部", saved.get().getDeptName());
        assertEquals(9001L, saved.get().getCustodianId().longValue());
        assertEquals("张三", saved.get().getCustodianName());
        assertEquals(55L, saved.get().getSiteId().longValue());
        assertEquals("厂区/A 车间", saved.get().getSiteName());
    }

    @Test
    @DisplayName("删除守卫：非IDLE拒绝；有业务记录拒绝")
    void deleteGuardedByStatusAndRecords()
    {
        AssetInfo inUse = asset(1L, "STRAIGHT_LINE");
        inUse.setAssetStatus("IN_USE");
        ServiceException statusEx = assertThrows(ServiceException.class,
                () -> serviceWithExisting(inUse, 0L).deleteAsset(1L));
        assertTrue(statusEx.getMessage().contains("仅闲置"));

        AssetInfo idle = asset(2L, "STRAIGHT_LINE");
        idle.setAssetStatus("IDLE");
        ServiceException recordsEx = assertThrows(ServiceException.class,
                () -> serviceWithExisting(idle, 1L).deleteAsset(2L));
        assertTrue(recordsEx.getMessage().contains("业务记录"));
    }

    @Test
    @DisplayName("删除：闲置且无折旧无台账记录时清理扩展并逻辑删除")
    void deleteRemovesIdleAsset()
    {
        AssetInfo idle = asset(3L, "STRAIGHT_LINE");
        idle.setAssetStatus("IDLE");
        AssetInfoServiceImpl service = serviceWithExisting(idle, 0L);
        assertDoesNotThrow(() -> service.deleteAsset(3L));
    }

    private static AssetInfoSaveDTO baseDto()
    {
        AssetInfoSaveDTO dto = new AssetInfoSaveDTO();
        dto.setAssetName("注塑机");
        dto.setAssetCategory("EQUIPMENT");
        dto.setOriginalValue(new BigDecimal("100000.00"));
        dto.setResidualRate(new BigDecimal("5.00"));
        dto.setUsefulLifeMonths(60);
        dto.setEnableDate(LocalDate.of(2026, 12, 1));
        return dto;
    }

    private static AssetInfo asset(long id, String method)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(id);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-000" + id);
        asset.setAssetName("资产" + id);
        asset.setAssetCategory("EQUIPMENT");
        asset.setOriginalValue(new BigDecimal("100000.00"));
        asset.setResidualRate(new BigDecimal("5.00"));
        asset.setResidualValue(new BigDecimal("5000.00"));
        asset.setAccumulatedDepreciation(BigDecimal.ZERO);
        asset.setNetValue(new BigDecimal("100000.00"));
        asset.setUsefulLifeMonths(60);
        asset.setDepreciationMethod(method);
        asset.setAssetStatus("IDLE");
        return asset;
    }

    private static AssetInfoServiceImpl service(AtomicReference<AssetInfo> saved, BigDecimal accumulated)
    {
        return build(null, saved, 0L, accumulated);
    }

    private static AssetInfoServiceImpl serviceWithExisting(AssetInfo existing, long businessRecords)
    {
        return build(existing, new AtomicReference<>(), businessRecords, existing.getAccumulatedDepreciation());
    }

    private static AssetInfoServiceImpl build(AssetInfo existing, AtomicReference<AssetInfo> saved,
            long businessRecords, BigDecimal accumulated)
    {
        AssetInfoServiceImpl service = new AssetInfoServiceImpl();
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "assetInfoMapper",
                AssetTestSupport.proxy(AssetInfoMapper.class, (methodName, args) -> {
                    switch (methodName)
                    {
                        case "insert":
                            saved.set((AssetInfo) args[0]);
                            ((AssetInfo) args[0]).setId(100L);
                            return 1;
                        case "selectById":
                            return existing;
                        case "selectByIdForUpdate":
                            return existing;
                        case "selectCount":
                            return businessRecords;
                        case "countByAssetCodeIncludeDeleted":
                            return 0L;
                        case "updateById":
                            return 1;
                        case "update":
                            return 1;
                        case "deleteById":
                            return 1;
                        default:
                            throw new UnsupportedOperationException("未预期的资产 Mapper 调用: " + methodName);
                    }
                }));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "depreciationDetailMapper",
                AssetTestSupport.proxy(AssetDepreciationDetailMapper.class, (methodName, args) -> {
                    if ("selectCount".equals(methodName))
                    {
                        return accumulated.signum() > 0 ? 1L : 0L;
                    }
                    throw new UnsupportedOperationException(methodName);
                }));
        // 删除守卫要依次查变更/点检/维修/报废四张台账，计划里的测试替身漏了这四个 Mapper，
        // 这里补齐：任一计数为 businessRecords 即代表存在业务记录
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "changeRecordMapper",
                businessRecordMapper(AssetChangeRecordMapper.class, businessRecords));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "inspectionRecordMapper",
                businessRecordMapper(AssetInspectionRecordMapper.class, businessRecords));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "repairRecordMapper",
                businessRecordMapper(AssetRepairRecordMapper.class, businessRecords));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "scrapRecordMapper",
                businessRecordMapper(AssetScrapRecordMapper.class, businessRecords));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "businessCodeService",
                AssetTestSupport.proxy(IBusinessCodeService.class, (methodName, args) -> "AST-20261202-0001"));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "deptService",
                AssetTestSupport.proxy(ISysDeptService.class, (methodName, args) -> {
                    SysDept dept = new SysDept();
                    dept.setDeptId((Long) args[0]);
                    dept.setDeptName("生产部");
                    return dept;
                }));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "userService",
                AssetTestSupport.proxy(ISysUserService.class, (methodName, args) -> {
                    SysUser user = new SysUser();
                    user.setUserId((Long) args[0]);
                    user.setUserName("zhangsan");
                    user.setCnName("张三");
                    return user;
                }));
        AssetSiteSupport siteSupport = new AssetSiteSupport();
        AssetTestSupport.inject(siteSupport, AssetSiteSupport.class, "siteMapper",
                AssetTestSupport.proxy(SiteMapper.class, (methodName, args) -> {
                    if ("selectById".equals(methodName))
                    {
                        Long id = (Long) args[0];
                        Site site = new Site();
                        site.setId(id);
                        site.setSiteName(id == 10L ? "厂区" : "A 车间");
                        site.setNodePath(id == 10L ? "/0/10/" : "/0/10/55/");
                        site.setStatus("ENABLED");
                        return site;
                    }
                    throw new UnsupportedOperationException(methodName);
                }));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "siteSupport", siteSupport);
        // 删除成功路径会清理 6 张扩展/关联表，身统一返回 1
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "equipmentMapper", deleteMapper(AssetEquipmentInfoMapper.class));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "productMapper", deleteMapper(AssetEquipmentProductRelationMapper.class));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "purchaseMapper", deleteMapper(AssetPurchaseRelationMapper.class));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "computerMapper", deleteMapper(AssetComputerInfoMapper.class));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "serverMapper", deleteMapper(AssetServerInfoMapper.class));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "cameraMapper", deleteMapper(AssetCameraInfoMapper.class));
        AssetTestSupport.inject(service, AssetInfoServiceImpl.class, "materialMapper", AssetTestSupport.unused(MaterialMapper.class));
        return service;
    }

    private static <T> T deleteMapper(Class<T> mapperType)
    {
        return AssetTestSupport.proxy(mapperType, (methodName, args) -> {
            if ("delete".equals(methodName))
            {
                return 1;
            }
            throw new UnsupportedOperationException(mapperType.getSimpleName() + "." + methodName);
        });
    }

    private static <T> T businessRecordMapper(Class<T> mapperType, long businessRecords)
    {
        return AssetTestSupport.proxy(mapperType, (methodName, args) -> {
            if ("selectCount".equals(methodName))
            {
                return businessRecords;
            }
            throw new UnsupportedOperationException(mapperType.getSimpleName() + "." + methodName);
        });
    }
}
