package com.bory.print.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.print.domain.Printer;

/**
 * 打印机 服务层
 *
 * @author bory
 */
public interface IPrinterService
{
    /**
     * 分页查询打印机
     */
    IPage<Printer> selectPrinterPage(Page<Printer> page, Printer query);

    /**
     * 启用中的打印机（下拉用，默认打印机排前）
     */
    List<Printer> selectEnabledPrinters();

    /**
     * 按编码查询
     */
    Printer selectPrinterByCode(String printerCode);

    /**
     * 某打印代理绑定的启用打印机（代理拉取任务用）
     */
    List<Printer> selectByAgent(String agentCode);

    /**
     * 按主键查询
     */
    Printer selectPrinterById(Long id);

    /**
     * 新增（编码唯一，设默认时自动取消其他默认）
     */
    int createPrinter(Printer printer);

    /**
     * 修改（编码不可改）
     */
    int updatePrinter(Printer printer);

    /**
     * 删除
     */
    int deletePrinter(Long[] ids);

    /**
     * 心跳上报（代理迭代接入）
     */
    int heartbeat(String printerCode);

    /**
     * 心跳上报（指定操作者，供匿名打印代理通道使用）
     */
    int heartbeat(String printerCode, String operator);
}
