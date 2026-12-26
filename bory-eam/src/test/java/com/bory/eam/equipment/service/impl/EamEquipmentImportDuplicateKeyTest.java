package com.bory.eam.equipment.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;
import com.bory.fms.asset.domain.AssetCategory;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.mapper.AssetCategoryMapper;
import com.bory.fms.asset.mapper.AssetEquipmentInfoMapper;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import com.bory.system.number.service.BusinessNumberService;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * C-04（原 gad c04 套件随设备链迁入 bory-eam）：设备引入撞唯一键必须降级为跳过、
 * 不拖垮整批，且 warn 日志带异常原因——吞掉 cause 会让取号故障无法定位。
 */
@ExtendWith(MockitoExtension.class)
class EamEquipmentImportDuplicateKeyTest
{
    @Mock
    private EamEquipmentMapper equipmentMapper;

    @Mock
    private AssetInfoMapper assetInfoMapper;

    @Mock
    private AssetCategoryMapper assetCategoryMapper;

    @Mock
    private AssetEquipmentInfoMapper assetEquipmentInfoMapper;

    @Mock
    private BusinessNumberService businessNumberService;

    @InjectMocks
    private EamEquipmentServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        assistant.setCurrentNamespace(EamEquipmentMapper.class.getName());
        TableInfoHelper.initTableInfo(assistant, EamEquipment.class);
    }

    @Test
    void duplicateKeyDegradestoSkipAndLogsCause()
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(2L);
        asset.setAssetCode("AST002");
        asset.setAssetName("设备A");
        asset.setCategoryId(4L);
        asset.setAssetStatus("IDLE");
        AssetCategory category = new AssetCategory();
        category.setId(4L);
        category.setCategoryCode("B01");
        category.setCategoryName("设备类");

        when(assetInfoMapper.selectById(2L)).thenReturn(asset);
        when(assetCategoryMapper.selectById(4L)).thenReturn(category);
        when(equipmentMapper.selectCount(any())).thenReturn(0L);
        when(businessNumberService.generate(anyString(), any(Map.class))).thenReturn("EQ-001");
        when(equipmentMapper.insert(any(EamEquipment.class)))
                .thenThrow(new DuplicateKeyException("uk_equipment_code_active"));

        Logger logger = (Logger) LoggerFactory.getLogger(EamEquipmentServiceImpl.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try
        {
            var result = service.importEquipments(List.of(2L));
            assertEquals(0, result.getSuccessCount());
            assertEquals(1, result.getSkipCount());
            boolean found = false;
            for (var event : appender.list)
            {
                String message = event.getFormattedMessage();
                if (event.getLevel() == Level.WARN && message != null
                        && message.contains("设备引入唯一键冲突降级跳过")
                        && message.contains("assetId=2") && message.contains("assetCode=AST002")
                        && message.contains("reason=设备编号在本公司内重复（取号异常，请排查编号规则）"))
                {
                    assertTrue(event.getThrowableProxy() != null
                                    && DuplicateKeyException.class.getName().equals(event.getThrowableProxy().getClassName()),
                            "warn 日志必须携带 DuplicateKeyException 原因");
                    found = true;
                }
            }
            if (!found)
            {
                fail("未捕获到降级跳过的 warn 日志");
            }
        }
        finally
        {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
