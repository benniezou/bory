package com.bory;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;

/**
 * 启动程序
 *
 * @author bory
 */
@SpringBootApplication(exclude = { DataSourceAutoConfiguration.class })
// Mapper 扫描必须在装配层声明：只有 bory-admin 同时依赖 system/quartz/dataproc，
// 写在这里每个包都能被 IDEA 解析到；放在 bory-framework 会因跨模块包不存在而误报“找不到 Bean”。
// 新增模块的 mapper 包需要同步加到这个列表。
@MapperScan({ "com.bory.system.mapper", "com.bory.system.number.mapper", "com.bory.quartz.mapper", "com.bory.dataproc.mapper",
        "com.bory.weaver.mapper", "com.bory.supplier.mapper", "com.bory.customer.mapper",
        "com.bory.customer.contract.mapper",
        "com.bory.material.mapper", "com.bory.site.mapper", "com.bory.purchase.mapper",
        "com.bory.inv.mapper", "com.bory.qc.mapper", "com.bory.sales.mapper",
        "com.bory.production.mapper", "com.bory.asset.mapper",
        "com.bory.outsource.mapper", "com.bory.mold.mapper",
        "com.bory.eam.mapper", "com.bory.equipment.mapper",
        "com.bory.exchange.mapper" })
public class BoryApplication
{
    public static void main(String[] args)
    {
        // System.setProperty("spring.devtools.restart.enabled", "false");
        SpringApplication.run(BoryApplication.class, args);
        System.out.println("<<<<<<<<<< 启动成功 >>>>>>>>>>");
    }
}
