package com.bory.exchange.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 汇率模块装配开关。
 * <p>
 * 项目其余定时能力走 Quartz（bory-quartz），汇率同步是模块内轻量任务，
 * 使用 Spring 原生调度即可；@EnableScheduling 放在这里避免污染主启动类。
 * </p>
 *
 * @author bory
 */
@Configuration
@EnableScheduling
public class ExchangeRateConfig
{
}
