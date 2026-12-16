package com.bory.mes.mold.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bory.mes.mold.service.impl.MoldUsageServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.mes.mold.domain.MoldUsage;
import com.bory.mes.mold.mapper.MoldUsageMapper;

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
}
