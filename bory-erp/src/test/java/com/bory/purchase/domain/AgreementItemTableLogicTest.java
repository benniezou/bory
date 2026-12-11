package com.bory.purchase.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.Field;

import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;

/**
 * BORY-12-0078：agreement_item 有 del_flag 列（索引含删列），实体必须启用逻辑删除，
 * 服务删除走 UPDATE del_flag='2' 而非物理 DELETE。
 */
class AgreementItemTableLogicTest
{
    @Test
    void delFlagMapsLogicalDeleteConvention()
    {
        Field field = findDelFlag();
        assertNotNull(field, "AgreementItem 必须声明 delFlag 字段");
        TableLogic logic = field.getAnnotation(TableLogic.class);
        assertNotNull(logic, "delFlag 必须标注 @TableLogic");
        assertEquals("0", logic.value());
        assertEquals("2", logic.delval());
        TableField tableField = field.getAnnotation(TableField.class);
        assertNotNull(tableField);
        assertEquals("del_flag", tableField.value());
    }

    private Field findDelFlag()
    {
        try
        {
            return AgreementItem.class.getDeclaredField("delFlag");
        }
        catch (NoSuchFieldException e)
        {
            return null;
        }
    }
}
