package com.bory.framework.config;

import java.sql.Connection;
import java.sql.Statement;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.alibaba.druid.pool.DruidDataSource;

/**
 * 启动期数据源显式初始化与连通性校验（START-05-01）。
 */
public final class DataSourceStartupValidator
{
    private static final Logger log = LoggerFactory.getLogger(DataSourceStartupValidator.class);

    public static final String VALIDATION_SQL = "SELECT 1";

    private DataSourceStartupValidator()
    {
    }

    public static void initializeAndValidate(DataSource dataSource, String name)
    {
        if (dataSource == null)
        {
            throw new IllegalStateException("数据源 [" + name + "] 未配置，拒绝启动");
        }
        try
        {
            if (dataSource instanceof DruidDataSource druidDataSource)
            {
                druidDataSource.init();
            }
            try (Connection connection = dataSource.getConnection();
                    Statement statement = connection.createStatement())
            {
                statement.execute(VALIDATION_SQL);
            }
            log.info("数据源 [{}] 启动初始化与连通性校验通过", name);
        }
        catch (Exception e)
        {
            throw new IllegalStateException("数据源 [" + name + "] 启动初始化或连通性校验失败，拒绝启动（"
                    + e.getClass().getSimpleName() + "）", e);
        }
    }
}
