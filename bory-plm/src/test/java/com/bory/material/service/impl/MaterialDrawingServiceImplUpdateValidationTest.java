package com.bory.material.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.baomidou.mybatisplus.spring.repository.CrudRepository;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.MaterialDrawing;
import com.bory.material.mapper.MaterialDrawingMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * P4-027：图纸编辑为部分更新接口（不触发 bean @Valid），
 * drawingType 枚举须在服务层兜底校验，非法值不得写入库。
 */
class MaterialDrawingServiceImplUpdateValidationTest
{
    private MaterialDrawingMapper drawingMapper;

    private MaterialDrawingServiceImpl service;

    @BeforeEach
    void setUp()
    {
        drawingMapper = mock(MaterialDrawingMapper.class);
        service = new MaterialDrawingServiceImpl();
        inject("baseMapper", drawingMapper);
    }

    @Test
    void updateRejectsIllegalDrawingType()
    {
        when(drawingMapper.selectById(7L)).thenReturn(existing());
        MaterialDrawing submit = new MaterialDrawing();
        submit.setId(7L);
        submit.setDrawingType("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateDrawing(submit));
        assertTrue(e.getMessage().contains("图纸类型"));
    }

    @Test
    void updateAcceptsLegalDrawingType()
    {
        when(drawingMapper.selectById(7L)).thenReturn(existing());
        when(drawingMapper.updateById(any(MaterialDrawing.class))).thenReturn(1);
        MaterialDrawing submit = new MaterialDrawing();
        submit.setId(7L);
        submit.setDrawingType("2");

        assertEquals(1, service.updateDrawing(submit));
    }

    private MaterialDrawing existing()
    {
        MaterialDrawing drawing = new MaterialDrawing();
        drawing.setId(7L);
        drawing.setMaterialId(5L);
        drawing.setDrawingNo("DWG-001");
        drawing.setDrawingType("1");
        drawing.setDrawingVersion("A");
        drawing.setIsCurrent("0");
        drawing.setStatus("0");
        return drawing;
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = CrudRepository.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
