package com.bory.mold.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.site.domain.Site;
import com.bory.site.mapper.SiteMapper;
import com.bory.mold.domain.Mold;
import com.bory.mold.domain.MoldLifeRecord;
import com.bory.mold.domain.MoldLocationLog;
import com.bory.mold.domain.MoldStatusLog;
import com.bory.mold.domain.MoldTypeConfig;
import com.bory.mold.domain.dto.MoldOwnershipDTO;
import com.bory.mold.domain.dto.MoldSaveDTO;
import com.bory.mold.domain.dto.MoldScrapDTO;
import com.bory.mold.domain.dto.MoldSiteChangeDTO;
import com.bory.mold.mapper.MoldComponentMapper;
import com.bory.mold.mapper.MoldFileMapper;
import com.bory.mold.mapper.MoldLifeRecordMapper;
import com.bory.mold.mapper.MoldLocationLogMapper;
import com.bory.mold.mapper.MoldMapper;
import com.bory.mold.mapper.MoldProductMapper;
import com.bory.mold.mapper.MoldStatusLogMapper;
import com.bory.mold.service.impl.MoldServiceImpl;
import com.bory.mold.service.impl.MoldSiteSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 模具主档服务单测：建档 INIT 台账、所有权/asset_id 校验、编号预检、删除守卫与状态动作。
 * <p>
 * Mapper 与状态机均用动态代理替身，服务实例反射注入；SQL 语义（唯一键、逻辑删除、
 * 分页）由实库冒烟覆盖，这里只锁定 Java 侧的业务分支。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldServiceTest
{
    private static final long MOLD_ID = 7001L;

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), Mold.class);
    }

    @Test
    @DisplayName("建档：状态 DRAFT、寿命基线 0，同事务写 INIT:<id> 台账")
    void insertWritesInitialLifeRecord()
    {
        Fixture fixture = new Fixture();

        Long id = fixture.service().insertMold(companyDto(), "tester");

        assertEquals(MOLD_ID, id.longValue());
        Mold written = fixture.inserted;
        assertNotNull(written);
        assertEquals("DRAFT", written.getStatus());
        assertEquals(Integer.valueOf(1), written.getEnabled());
        assertEquals("COUNTER", written.getLifeMethod());
        assertEquals("次", written.getLifeUnit());
        assertEquals(0, written.getCurrentLife().signum());
        assertEquals(0, new BigDecimal("100000").compareTo(written.getRemainingLife()));
        // warning_life 空时按类型 warning_rate=70% 推算
        assertEquals(0, new BigDecimal("70000").compareTo(written.getWarningLife()));
        assertEquals("NONE", written.getLifeWarningLevel());

        assertEquals(1, fixture.lifeRecords.size());
        MoldLifeRecord init = fixture.lifeRecords.get(0);
        assertEquals("INIT:" + MOLD_ID, init.getIdemKey());
        assertEquals("INITIAL", init.getChangeType());
        assertEquals("MANUAL", init.getSourceType());
        assertEquals(0, init.getChangeQty().signum());
        assertEquals(0, init.getBeforeLife().signum());
        assertEquals(0, init.getAfterLife().signum());
        assertEquals("COUNTER", init.getLifeMethod());
        assertEquals("tester", init.getCreateBy());
        assertNotNull(init.getCreateTime());
    }

    @Test
    @DisplayName("建档：客户模具带 asset_id 被拒")
    void insertRejectsAssetForCustomerOwnership()
    {
        Fixture fixture = new Fixture();
        MoldSaveDTO dto = companyDto();
        dto.setOwnershipType("CUSTOMER");
        dto.setOwnerPartyType("CUSTOMER");
        dto.setOwnerPartyId(88L);
        dto.setAssetId(66L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertMold(dto, "tester"));

        assertTrue(ex.getMessage().contains("不允许关联固定资产"));
        assertNull(fixture.inserted);
        assertTrue(fixture.lifeRecords.isEmpty());
    }

    @Test
    @DisplayName("建档：非公司所有权未填所有方被拒")
    void insertRequiresOwnerPartyForNonCompany()
    {
        Fixture fixture = new Fixture();
        MoldSaveDTO dto = companyDto();
        dto.setOwnershipType("LEASED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertMold(dto, "tester"));

        assertTrue(ex.getMessage().contains("必须填写所有方"));
        assertNull(fixture.inserted);
    }

    @Test
    @DisplayName("建档：编号重复被拒")
    void insertRejectsDuplicateMoldCode()
    {
        Fixture fixture = new Fixture();
        fixture.activeCodeCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().insertMold(companyDto(), "tester"));

        assertTrue(ex.getMessage().contains("模具编号已存在"));
        assertNull(fixture.inserted);
    }

    @Test
    @DisplayName("删除：AVAILABLE 被拒")
    void deleteRejectsAvailableMold()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("AVAILABLE");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().deleteMold(1001L));

        assertTrue(ex.getMessage().contains("仅草稿或已报废"));
        assertTrue(fixture.deletes.isEmpty());
    }

    @Test
    @DisplayName("删除：DRAFT 允许并物理清理产品/组件/附件")
    void deleteDraftCleansChildTables()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("DRAFT");

        fixture.service().deleteMold(1001L);

        assertEquals(List.of("product", "component", "file", "mold"), fixture.deletes);
    }

    @Test
    @DisplayName("提交验收：DRAFT → PENDING_ACCEPTANCE")
    void submitMovesDraftToPending()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("DRAFT");

        fixture.service().submitAcceptance(1001L, "tester");

        assertEquals(1, fixture.statusCalls.size());
        assertEquals("PENDING_ACCEPTANCE", fixture.statusCalls.get(0).target);
        assertEquals("MANUAL", fixture.statusCalls.get(0).sourceType);
        assertEquals("提交验收", fixture.statusCalls.get(0).reason);
    }

    @Test
    @DisplayName("提交验收：非草稿被拒")
    void submitRejectsNonDraft()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("AVAILABLE");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().submitAcceptance(1001L, "tester"));

        assertTrue(ex.getMessage().contains("仅草稿状态"));
        assertTrue(fixture.statusCalls.isEmpty());
    }

    @Test
    @DisplayName("验收通过：PENDING_ACCEPTANCE → AVAILABLE，并回填验收日期")
    void acceptMovesPendingToAvailableAndFillsDate()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("PENDING_ACCEPTANCE");

        fixture.service().acceptMold(1001L, "tester");

        assertEquals(1, fixture.updateCalls);
        assertEquals(1, fixture.statusCalls.size());
        assertEquals("AVAILABLE", fixture.statusCalls.get(0).target);
    }

    @Test
    @DisplayName("验收通过：非待验收状态被拒")
    void acceptRejectsNonPending()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("DRAFT");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().acceptMold(1001L, "tester"));

        assertTrue(ex.getMessage().contains("仅待验收状态"));
        assertTrue(fixture.statusCalls.isEmpty());
    }

    @Test
    @DisplayName("所有权变更：写状态日志记录旧→新与原因，离开 COMPANY 清空所有方")
    void ownershipChangeWritesStatusLog()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("AVAILABLE");

        MoldOwnershipDTO dto = new MoldOwnershipDTO();
        dto.setOwnershipType("CUSTOMER");
        dto.setOwnerPartyType("CUSTOMER");
        dto.setOwnerPartyId(88L);
        dto.setOwnerPartyName("客户A");
        dto.setChangeReason("转售客户");

        fixture.service().changeOwnership(1001L, dto, "tester");

        assertEquals(1, fixture.updateCalls);
        assertEquals(1, fixture.statusLogs.size());
        MoldStatusLog log = fixture.statusLogs.get(0);
        assertEquals("AVAILABLE", log.getBeforeStatus());
        assertEquals("AVAILABLE", log.getAfterStatus());
        assertEquals("MANUAL", log.getSourceType());
        assertTrue(log.getChangeReason().contains("COMPANY → CUSTOMER"));
        assertTrue(log.getChangeReason().contains("客户A"));
        assertTrue(log.getChangeReason().contains("转售客户"));
        assertEquals("tester", log.getCreateBy());
        assertNotNull(log.getCreateTime());
    }

    @Test
    @DisplayName("所有权变更：客户模具带 asset_id 被拒，不写日志")
    void ownershipChangeRejectsAssetForNonCompany()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("AVAILABLE");

        MoldOwnershipDTO dto = new MoldOwnershipDTO();
        dto.setOwnershipType("CUSTOMER");
        dto.setOwnerPartyType("CUSTOMER");
        dto.setOwnerPartyId(88L);
        dto.setAssetId(66L);
        dto.setChangeReason("转售客户");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().changeOwnership(1001L, dto, "tester"));

        assertTrue(ex.getMessage().contains("不允许关联固定资产"));
        assertEquals(0, fixture.updateCalls);
        assertTrue(fixture.statusLogs.isEmpty());
    }

    @Test
    @DisplayName("所有权变更：回到 COMPANY 清空所有方并保留固定资产")
    void ownershipChangeToCompanyClearsOwnerParty()
    {
        Fixture fixture = new Fixture();
        Mold existing = mold("AVAILABLE");
        existing.setOwnershipType("CUSTOMER");
        existing.setOwnerPartyType("CUSTOMER");
        existing.setOwnerPartyId(88L);
        existing.setOwnerPartyName("客户A");
        fixture.selected = existing;

        MoldOwnershipDTO dto = new MoldOwnershipDTO();
        dto.setOwnershipType("COMPANY");
        dto.setAssetId(66L);
        dto.setChangeReason("客户退回公司");

        fixture.service().changeOwnership(1001L, dto, "tester");

        assertEquals(1, fixture.updateCalls);
        assertTrue(fixture.updateParamsContain(66L));
        assertTrue(fixture.updateParamsContain(null));
        assertEquals(1, fixture.statusLogs.size());
    }

    @Test
    @DisplayName("位置移动：写 mold_location_log 前后值与名称快照")
    void siteChangeWritesLocationLog()
    {
        Fixture fixture = new Fixture();
        Mold existing = mold("AVAILABLE");
        existing.setSiteId(10L);
        existing.setSiteName("厂区/A车间");
        fixture.selected = existing;
        fixture.site = site(20L, "B车间");

        MoldSiteChangeDTO dto = new MoldSiteChangeDTO();
        dto.setSiteId(20L);
        dto.setChangeReason("移库");

        fixture.service().changeSite(1001L, dto, "tester");

        assertEquals(1, fixture.updateCalls);
        assertEquals(1, fixture.locationLogs.size());
        MoldLocationLog log = fixture.locationLogs.get(0);
        assertEquals(10L, log.getBeforeSiteId());
        assertEquals("厂区/A车间", log.getBeforeSiteName());
        assertEquals(20L, log.getAfterSiteId());
        assertEquals("B车间", log.getAfterSiteName());
        assertEquals("移库", log.getChangeReason());
        assertEquals("MANUAL", log.getSourceType());
        assertEquals("tester", log.getCreateBy());
    }

    @Test
    @DisplayName("位置移动：目标与当前一致幂等，不写日志")
    void siteChangeSameSiteIsIdempotent()
    {
        Fixture fixture = new Fixture();
        Mold existing = mold("AVAILABLE");
        existing.setSiteId(10L);
        existing.setSiteName("厂区/A车间");
        fixture.selected = existing;
        fixture.site = site(10L, "A车间");

        MoldSiteChangeDTO dto = new MoldSiteChangeDTO();
        dto.setSiteId(10L);
        dto.setChangeReason("重复提交");

        fixture.service().changeSite(1001L, dto, "tester");

        assertEquals(0, fixture.updateCalls);
        assertTrue(fixture.locationLogs.isEmpty());
    }

    @Test
    @DisplayName("报废：IN_USE 被拒")
    void scrapRejectsInUse()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("IN_USE");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().scrapMold(1001L, scrapDto("已损坏"), "tester"));

        assertTrue(ex.getMessage().contains("正在使用中"));
        assertTrue(fixture.statusCalls.isEmpty());
        assertEquals(0, fixture.updateCalls);
    }

    @Test
    @DisplayName("报废：存在 USING 使用记录被拒")
    void scrapRejectsActiveUsage()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("AVAILABLE");
        fixture.activeUsageCount = 1;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fixture.service().scrapMold(1001L, scrapDto("已损坏"), "tester"));

        assertTrue(ex.getMessage().contains("使用中的记录"));
        assertTrue(fixture.statusCalls.isEmpty());
    }

    @Test
    @DisplayName("报废：AVAILABLE → SCRAPPED 并置 enabled=0")
    void scrapWritesStatusAndDisables()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("AVAILABLE");

        fixture.service().scrapMold(1001L, scrapDto("寿命到期"), "tester");

        assertEquals(1, fixture.statusCalls.size());
        StatusCall call = fixture.statusCalls.get(0);
        assertEquals("SCRAPPED", call.target());
        assertEquals("MANUAL", call.sourceType());
        assertTrue(call.reason().contains("报废"));
        assertTrue(call.reason().contains("寿命到期"));
        assertEquals(1, fixture.updateCalls);
        assertTrue(fixture.updateParamsContain(0));
    }

    @Test
    @DisplayName("报废：已报废幂等返回")
    void scrapScrappedIsIdempotent()
    {
        Fixture fixture = new Fixture();
        fixture.selected = mold("SCRAPPED");

        fixture.service().scrapMold(1001L, scrapDto("重复报废"), "tester");

        assertTrue(fixture.statusCalls.isEmpty());
        assertEquals(0, fixture.updateCalls);
    }

    private static MoldScrapDTO scrapDto(String reason)
    {
        MoldScrapDTO dto = new MoldScrapDTO();
        dto.setChangeReason(reason);
        return dto;
    }

    private static Site site(long id, String name)
    {
        Site site = new Site();
        site.setId(id);
        site.setSiteName(name);
        site.setStatus("ENABLED");
        return site;
    }

    private static MoldSaveDTO companyDto()
    {
        MoldSaveDTO dto = new MoldSaveDTO();
        dto.setMoldCode("M-001");
        dto.setMoldName("测试模具");
        dto.setTypeCode("INJECTION");
        dto.setOwnershipType("COMPANY");
        dto.setDesignLife(new BigDecimal("100000"));
        dto.setCavityCount(1);
        return dto;
    }

    private static Mold mold(String status)
    {
        Mold mold = new Mold();
        mold.setId(1001L);
        mold.setMoldCode("M-001");
        mold.setMoldName("测试模具");
        mold.setTypeCode("INJECTION");
        mold.setOwnershipType("COMPANY");
        mold.setLifeMethod("COUNTER");
        mold.setDesignLife(new BigDecimal("100000"));
        mold.setCurrentLife(BigDecimal.ZERO);
        mold.setStatus(status);
        return mold;
    }

    private static MoldTypeConfig typeConfig()
    {
        MoldTypeConfig config = new MoldTypeConfig();
        config.setId(1L);
        config.setTypeCode("INJECTION");
        config.setTypeName("注塑模具");
        config.setLifeMethod("COUNTER");
        config.setAllowedLifeMethods("COUNTER,OUTPUT_QTY");
        config.setLifeUnit("次");
        config.setWarningRate(new BigDecimal("70.00"));
        config.setAlarmRate(new BigDecimal("85.00"));
        config.setCriticalRate(new BigDecimal("95.00"));
        config.setEnabled(1);
        config.setSortNo(1);
        return config;
    }

    /** 用例内可变状态：Mapper 替身把写操作记到这里，由断言读取 */
    private static final class Fixture
    {
        Mold selected;
        Site site;
        long activeCodeCount;
        long activeUsageCount;
        int updateRows = 1;
        int updateCalls;
        Mold inserted;
        Map<String, Object> lastUpdateParams;
        final List<MoldLifeRecord> lifeRecords = new ArrayList<>();
        final List<MoldStatusLog> statusLogs = new ArrayList<>();
        final List<MoldLocationLog> locationLogs = new ArrayList<>();
        final List<StatusCall> statusCalls = new ArrayList<>();
        final List<String> deletes = new ArrayList<>();

        /** update wrapper 的命名参数里是否包含指定值（\u6bd4\u5982 enabled=0、asset_id=66、null 清空） */
        boolean updateParamsContain(Object value)
        {
            return lastUpdateParams != null
                    && lastUpdateParams.values().stream().anyMatch(item -> Objects.equals(item, value));
        }

        MoldServiceImpl service()
        {
            MoldServiceImpl service = new MoldServiceImpl();
            inject(service, "moldMapper", proxy(MoldMapper.class, (methodName, args) -> {
                switch (methodName)
                {
                    case "selectByIdForUpdate":
                    case "selectById":
                        return selected;
                    case "insert":
                        Mold row = (Mold) args[0];
                        row.setId(MOLD_ID);
                        inserted = row;
                        return 1;
                    case "countByActiveMoldCode":
                        return activeCodeCount;
                    case "countActiveUsage":
                        return activeUsageCount;
                    case "deleteById":
                        deletes.add("mold");
                        return 1;
                    case "update":
                        updateCalls++;
                        if (args.length > 1 && args[1] instanceof AbstractWrapper<?, ?, ?> wrapper)
                        {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> params = wrapper.getParamNameValuePairs();
                            lastUpdateParams = params;
                        }
                        return updateRows;
                    default:
                        throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
                }
            }));
            inject(service, "moldProductMapper", proxy(MoldProductMapper.class, (methodName, args) -> {
                if ("deleteByMoldId".equals(methodName))
                {
                    deletes.add("product");
                    return 0;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "moldComponentMapper", proxy(MoldComponentMapper.class, (methodName, args) -> {
                if ("deleteByMoldId".equals(methodName))
                {
                    deletes.add("component");
                    return 0;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "moldFileMapper", proxy(MoldFileMapper.class, (methodName, args) -> {
                if ("deleteByMoldId".equals(methodName))
                {
                    deletes.add("file");
                    return 0;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "moldLifeRecordMapper", proxy(MoldLifeRecordMapper.class, (methodName, args) -> {
                if ("insert".equals(methodName))
                {
                    lifeRecords.add((MoldLifeRecord) args[0]);
                    return 1;
                }
                throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }));
            inject(service, "moldStatusLogMapper", proxy(MoldStatusLogMapper.class,
                    (methodName, args) -> {
                        if ("insert".equals(methodName))
                        {
                            statusLogs.add((MoldStatusLog) args[0]);
                            return 1;
                        }
                        throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
                    }));
            inject(service, "moldLocationLogMapper", proxy(MoldLocationLogMapper.class,
                    (methodName, args) -> {
                        if ("insert".equals(methodName))
                        {
                            locationLogs.add((MoldLocationLog) args[0]);
                            return 1;
                        }
                        throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
                    }));
            inject(service, "moldTypeConfigService", proxy(IMoldTypeConfigService.class,
                    (methodName, args) -> {
                        if ("selectTypeList".equals(methodName))
                        {
                            return List.of(typeConfig());
                        }
                        throw new UnsupportedOperationException("未预期的服务调用: " + methodName);
                    }));
            MoldSiteSupport siteSupport = new MoldSiteSupport();
            inject(siteSupport, "siteMapper", proxy(SiteMapper.class, (methodName, args) -> {
                if ("selectById".equals(methodName) && site != null)
                {
                    return site;
                }
                throw new UnsupportedOperationException("本用例不应访问地点: " + methodName);
            }));
            inject(service, "moldSiteSupport", siteSupport);
            inject(service, "moldStateService", proxy(IMoldStateService.class, (methodName, args) -> {
                if ("changeStatus".equals(methodName))
                {
                    statusCalls.add(new StatusCall((String) args[1], (String) args[2], (String) args[4]));
                    return null;
                }
                throw new UnsupportedOperationException("未预期的状态机调用: " + methodName);
            }));
            return service;
        }
    }

    private record StatusCall(String target, String sourceType, String reason)
    {
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("注入替身失败: " + fieldName, e);
        }
    }

    @FunctionalInterface
    private interface FakeHandler
    {
        Object invoke(String methodName, Object[] args) throws Exception;
    }

    private static <T> T proxy(Class<T> type, FakeHandler handler)
    {
        InvocationHandler invocationHandler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class)
            {
                switch (method.getName())
                {
                    case "toString":
                        return type.getSimpleName() + "替身";
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        throw new UnsupportedOperationException(method.getName());
                }
            }
            return handler.invoke(method.getName(), args == null ? new Object[0] : args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, invocationHandler));
    }
}
