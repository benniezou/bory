package com.bory.eam.mold.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bory.eam.mold.service.impl.MoldUsageServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.eam.mold.domain.MoldUsage;
import com.bory.eam.mold.mapper.MoldUsageMapper;

/**
 * 模具进行中（USING）使用记录只读查询（Q091 / BORY-12-0170，MES 报工接线入口）。
 * <p>
 * uk_mold_active 保证同一模具至多一条 USING；本方法只读不锁，空入参直接返回 null
 * 且不触碰 Mapper（报工侧未传 mold_id 的历史口径零开销）。
 * </p>
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class MoldUsageOpenQueryTest
{
    @Mock
    private MoldUsageMapper moldUsageMapper;

    @InjectMocks
    private MoldUsageServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                MoldUsage.class);
    }

    @Test
    void nullMoldIdReturnsNullWithoutQuery()
    {
        assertNull(service.selectOpenUsageByMold(null));
        verifyNoInteractions(moldUsageMapper);
    }

    @Test
    void returnsUsingRecord()
    {
        MoldUsage using = new MoldUsage();
        using.setId(600L);
        using.setMoldId(500L);
        using.setStatus("USING");
        when(moldUsageMapper.selectOne(any())).thenReturn(using);

        MoldUsage result = service.selectOpenUsageByMold(500L);

        assertNotNull(result);
        assertEquals(600L, result.getId());
        assertEquals("USING", result.getStatus());
    }

    @Test
    void noOpenUsageReturnsNull()
    {
        when(moldUsageMapper.selectOne(any())).thenReturn(null);
        assertNull(service.selectOpenUsageByMold(500L));
    }

    @Test
    void nullOrderReturnsEmptyWithoutQuery()
    {
        assertEquals(java.util.List.of(), service.selectOpenProductionsByOrder(null));
        verifyNoInteractions(moldUsageMapper);
    }

    /** EAM-B3b 工单终态自动下模谓词：production_order_id + usage_type=PRODUCTION + status=USING */
    @Test
    void openProductionsByOrderQueryPinsWrapper()
    {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MoldUsage>[] captured =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper[1];
        when(moldUsageMapper.selectList(any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return java.util.List.of();
        });

        service.selectOpenProductionsByOrder(800L);

        String sql = captured[0].getSqlSegment();
        org.junit.jupiter.api.Assertions.assertTrue(sql.contains("production_order_id"), sql);
        org.junit.jupiter.api.Assertions.assertTrue(sql.contains("usage_type"), sql);
        org.junit.jupiter.api.Assertions.assertTrue(sql.contains("status"), sql);
        java.util.Collection<Object> params = captured[0].getParamNameValuePairs().values();
        org.junit.jupiter.api.Assertions.assertTrue(params.contains(800L), params.toString());
        org.junit.jupiter.api.Assertions.assertTrue(params.contains("PRODUCTION"), params.toString());
        org.junit.jupiter.api.Assertions.assertTrue(params.contains("USING"), params.toString());
    }
}
