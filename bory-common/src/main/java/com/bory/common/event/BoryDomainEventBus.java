package com.bory.common.event;

import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 领域事件发布门面（A-13）。
 * <p>
 * 目的不是包一层壳，而是给"谁在发事件"留一个可清点、可加料的唯一入口：发布点原本散在
 * erp/mes/gad/dataproc 五个 Service 里直接持有 {@link ApplicationEventPublisher}，
 * 要把同步事件收敛到发件箱（A-15）或统一改成提交后发布时，只能逐处改并连带改测试。
 * </p>
 * <p>
 * 本门面实现 {@link ApplicationEventPublisher} 并原样委派给容器，因此
 * ①既有 {@code @EventListener}/{@code @TransactionalEventListener} 的时序与事务语义完全不变，
 * ②迁移可按模块增量进行——字段声明换成 {@code BoryDomainEventBus} 即可，调用处仍写 {@code publishEvent(...)}。
 * </p>
 */
@Component
public class BoryDomainEventBus implements ApplicationEventPublisher
{
    private final ApplicationContext applicationContext;

    public BoryDomainEventBus(ApplicationContext applicationContext)
    {
        this.applicationContext = applicationContext;
    }

    @Override
    public void publishEvent(ApplicationEvent event)
    {
        applicationContext.publishEvent(event);
    }

    @Override
    public void publishEvent(Object event)
    {
        applicationContext.publishEvent(event);
    }
}
