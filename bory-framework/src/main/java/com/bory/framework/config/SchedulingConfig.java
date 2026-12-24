package com.bory.framework.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring 原生调度统一开关。
 * <p>
 * 定时调度属于应用基础设施能力，由 framework 层统一启用，
 * 避免业务模块各自挂载 @EnableScheduling 导致装配顺序和职责混乱。
 * </p>
 *
 * @author bory
 */
@Configuration
@EnableScheduling
public class SchedulingConfig
{
}
