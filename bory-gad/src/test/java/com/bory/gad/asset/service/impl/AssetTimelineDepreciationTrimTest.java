package com.bory.gad.asset.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.asset.domain.AssetChangeRecord;
import com.bory.gad.asset.domain.AssetDepreciationDetail;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.domain.AssetScrapRecord;
import com.bory.gad.asset.domain.vo.AssetTimelineVO;
import com.bory.gad.asset.mapper.AssetBusinessRecordViewMapper;
import com.bory.gad.asset.mapper.AssetChangeRecordMapper;
import com.bory.gad.asset.mapper.AssetDepreciationDetailMapper;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.asset.mapper.AssetScrapRecordMapper;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.gad.asset.service.impl.AssetInfoServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * P4-050：资产时间线聚合的折旧明细必须持有 asset:depreciation:query，
 * 无权限时不查折旧表也不输出折旧条目；有权限时保持原有时间线语义。
 */
class AssetTimelineDepreciationTrimTest
{
    private AssetInfoMapper assetInfoMapper;

    private AssetChangeRecordMapper changeRecordMapper;

    private AssetBusinessRecordViewMapper businessRecordViewMapper;

    private AssetDepreciationDetailMapper depreciationDetailMapper;

    private AssetScrapRecordMapper scrapRecordMapper;

    private AssetInfoServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, AssetChangeRecord.class);
        TableInfoHelper.initTableInfo(assistant, AssetDepreciationDetail.class);
        TableInfoHelper.initTableInfo(assistant, AssetScrapRecord.class);
    }

    @org.junit.jupiter.api.BeforeEach
    void setUp()
    {
        assetInfoMapper = mock(AssetInfoMapper.class);
        changeRecordMapper = mock(AssetChangeRecordMapper.class);
        businessRecordViewMapper = mock(AssetBusinessRecordViewMapper.class);
        depreciationDetailMapper = mock(AssetDepreciationDetailMapper.class);
        scrapRecordMapper = mock(AssetScrapRecordMapper.class);
        service = new AssetInfoServiceImpl();
        inject("assetInfoMapper", assetInfoMapper);
        inject("changeRecordMapper", changeRecordMapper);
        inject("businessRecordViewMapper", businessRecordViewMapper);
        inject("depreciationDetailMapper", depreciationDetailMapper);
        inject("scrapRecordMapper", scrapRecordMapper);
        when(assetInfoMapper.selectById(5L)).thenReturn(new AssetInfo());
        when(changeRecordMapper.selectList(any())).thenReturn(List.of());
        when(businessRecordViewMapper.selectInspectionRecords(5L)).thenReturn(List.of());
        when(businessRecordViewMapper.selectRepairRecords(5L)).thenReturn(List.of());
        when(scrapRecordMapper.selectList(any())).thenReturn(List.of());
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void timelineHidesDepreciationWithoutPermission()
    {
        loginAs(Set.of("asset:info:query"));

        List<AssetTimelineVO> timeline = service.selectTimeline(5L);

        assertTrue(timeline.isEmpty());
        verify(depreciationDetailMapper, never()).selectList(any());
    }

    @Test
    void timelineIncludesDepreciationWithPermission()
    {
        loginAs(Set.of("asset:info:query", "asset:depreciation:query"));
        AssetDepreciationDetail detail = new AssetDepreciationDetail();
        detail.setPeriodMonth("2026-11");
        detail.setMonthDepreciationAmount(new BigDecimal("100.00"));
        when(depreciationDetailMapper.selectList(any())).thenReturn(List.of(detail));

        List<AssetTimelineVO> timeline = service.selectTimeline(5L);

        assertEquals(1, timeline.size());
        assertEquals("DEPRECIATION", timeline.get(0).getBizType());
        assertEquals("2026-11", timeline.get(0).getBizNo());
    }

    private void inject(String field, Object value)
    {
        try
        {
            java.lang.reflect.Field f = AssetInfoServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private void loginAs(Set<String> permissions)
    {
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setUserName("operator2");
        LoginUser loginUser = new LoginUser(2L, 100L, user, permissions);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
