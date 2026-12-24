package com.bory.quartz.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 定时任务调度测试
 * 
 * @author bory
 */
@Component("boryTask")
public class BoryTask
{
    private static final Logger log = LoggerFactory.getLogger(BoryTask.class);

    public void multipleParams(String s, Boolean b, Long l, Double d, Integer i)
    {
        log.info("执行多参方法： 字符串类型{}，布尔类型{}，长整型{}，浮点型{}，整形{}", s, b, l, d, i);
    }

    public void params(String params)
    {
        log.info("执行有参方法：{}", params);
    }

    public void noParams()
    {
        log.info("执行无参方法");
    }
}
