package com.bory.gad.base.sequence;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.base.sequence.domain.GadCodeSequence;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 编码流水单测共用：注册 {@link GadCodeSequence} 的 TableInfo 元数据，
 * 使 Lambda 条件构造器在无 Mapper 扫描的单测环境中也能解析列名。
 */
public final class CodeSequenceTestSupport {

    private CodeSequenceTestSupport() {
    }

    public static void initTableInfo() {
        if (TableInfoHelper.getTableInfo(GadCodeSequence.class) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("sequence-test");
        TableInfoHelper.initTableInfo(assistant, GadCodeSequence.class);
    }
}
