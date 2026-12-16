package com.bory.gad.purchase;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.PurchaseOrderLink;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.domain.RequisitionLine;
import com.bory.gad.purchase.domain.StockBalance;
import com.bory.gad.purchase.domain.StockCount;
import com.bory.gad.purchase.domain.StockCountLine;
import com.bory.gad.purchase.domain.StockFreeze;
import com.bory.gad.purchase.domain.StockPeriodClose;
import com.bory.gad.purchase.domain.StockPeriodSnapshot;
import com.bory.gad.purchase.domain.StockReversal;
import com.bory.gad.purchase.domain.StockScrap;
import com.bory.gad.purchase.domain.StockScrapLine;
import com.bory.gad.purchase.domain.StockTransaction;
import com.bory.gad.purchase.domain.StockTransfer;
import com.bory.gad.purchase.domain.StockTransferLine;
import com.bory.gad.purchase.domain.StockWarning;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 采购/库存单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册实体元数据。
 */
public final class PurchaseTestSupport {

    private PurchaseTestSupport() {
    }

    public static void initTableInfo() {
        register(Item.class);
        register(StockBalance.class);
        register(StockTransaction.class);
        register(StockTransfer.class);
        register(StockTransferLine.class);
        register(StockCount.class);
        register(StockCountLine.class);
        register(StockFreeze.class);
        register(StockScrap.class);
        register(StockScrapLine.class);
        register(StockWarning.class);
        register(StockPeriodClose.class);
        register(StockPeriodSnapshot.class);
        register(StockReversal.class);
        register(PurchaseOrderLink.class);
        register(Requisition.class);
        register(RequisitionLine.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("purchase-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
