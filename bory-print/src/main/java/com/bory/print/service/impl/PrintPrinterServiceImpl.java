package com.bory.print.service.impl;

import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.print.domain.PrintPrinter;
import com.bory.print.mapper.PrintPrinterMapper;
import com.bory.print.service.IPrintPrinterService;

/**
 * 打印机 服务实现
 *
 * @author bory
 */
@Service
public class PrintPrinterServiceImpl implements IPrintPrinterService
{
    @Autowired
    private PrintPrinterMapper printPrinterMapper;

    @Override
    public IPage<PrintPrinter> selectPrinterPage(Page<PrintPrinter> page, PrintPrinter query)
    {
        LambdaQueryWrapper<PrintPrinter> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(query.getPrinterCode()), PrintPrinter::getPrinterCode, query.getPrinterCode());
        wrapper.like(StringUtils.isNotEmpty(query.getPrinterName()), PrintPrinter::getPrinterName, query.getPrinterName());
        wrapper.eq(StringUtils.isNotEmpty(query.getConnectionType()), PrintPrinter::getConnectionType, query.getConnectionType());
        wrapper.eq(StringUtils.isNotEmpty(query.getStatus()), PrintPrinter::getStatus, query.getStatus());
        wrapper.orderByDesc(PrintPrinter::getIsDefault).orderByAsc(PrintPrinter::getPrinterCode);
        return printPrinterMapper.selectPage(page, wrapper);
    }

    @Override
    public List<PrintPrinter> selectEnabledPrinters()
    {
        LambdaQueryWrapper<PrintPrinter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintPrinter::getStatus, PrintPrinter.STATUS_ENABLED)
                .orderByDesc(PrintPrinter::getIsDefault)
                .orderByAsc(PrintPrinter::getPrinterCode);
        return printPrinterMapper.selectList(wrapper);
    }

    @Override
    public PrintPrinter selectPrinterByCode(String printerCode)
    {
        LambdaQueryWrapper<PrintPrinter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintPrinter::getPrinterCode, printerCode).last("LIMIT 1");
        return printPrinterMapper.selectOne(wrapper);
    }

    @Override
    public List<PrintPrinter> selectByAgent(String agentCode)
    {
        LambdaQueryWrapper<PrintPrinter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintPrinter::getAgentCode, agentCode)
                .eq(PrintPrinter::getStatus, PrintPrinter.STATUS_ENABLED)
                .orderByAsc(PrintPrinter::getPrinterCode);
        return printPrinterMapper.selectList(wrapper);
    }

    @Override
    public PrintPrinter selectPrinterById(Long id)
    {
        return printPrinterMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int createPrinter(PrintPrinter printer)
    {
        validate(printer);
        if (selectPrinterByCode(printer.getPrinterCode()) != null)
        {
            throw new ServiceException("打印机编码「" + printer.getPrinterCode() + "」已存在");
        }
        printer.setId(null);
        printer.setStatus(StringUtils.isEmpty(printer.getStatus()) ? PrintPrinter.STATUS_ENABLED : printer.getStatus());
        printer.setIsDefault(PrintPrinter.DEFAULT_YES.equals(printer.getIsDefault())
                ? PrintPrinter.DEFAULT_YES : PrintPrinter.DEFAULT_NO);
        printer.setDelFlag(0);
        printer.setCreateBy(SecurityUtils.getUsername());
        printer.setUpdateBy(SecurityUtils.getUsername());
        if (PrintPrinter.DEFAULT_YES.equals(printer.getIsDefault()))
        {
            clearDefault(null);
        }
        return printPrinterMapper.insert(printer);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updatePrinter(PrintPrinter printer)
    {
        PrintPrinter existing = requirePrinter(printer.getId());
        validate(printer);
        if (StringUtils.isNotEmpty(printer.getPrinterCode())
                && !printer.getPrinterCode().trim().equals(existing.getPrinterCode()))
        {
            throw new ServiceException("打印机编码不可修改");
        }
        existing.setPrinterName(printer.getPrinterName());
        existing.setConnectionType(printer.getConnectionType());
        existing.setAgentCode(printer.getAgentCode());
        existing.setPrinterAddr(printer.getPrinterAddr());
        existing.setLocation(printer.getLocation());
        existing.setStatus(StringUtils.isEmpty(printer.getStatus()) ? existing.getStatus() : printer.getStatus());
        existing.setIsDefault(PrintPrinter.DEFAULT_YES.equals(printer.getIsDefault())
                ? PrintPrinter.DEFAULT_YES : PrintPrinter.DEFAULT_NO);
        existing.setRemark(printer.getRemark());
        if (PrintPrinter.DEFAULT_YES.equals(existing.getIsDefault()))
        {
            clearDefault(existing.getId());
        }
        touch(existing);
        return printPrinterMapper.updateById(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deletePrinter(Long[] ids)
    {
        int rows = 0;
        for (Long id : ids)
        {
            requirePrinter(id);
            rows += printPrinterMapper.deleteById(id);
        }
        return rows;
    }

    @Override
    public int heartbeat(String printerCode)
    {
        return heartbeat(printerCode, SecurityUtils.getUsername());
    }

    @Override
    public int heartbeat(String printerCode, String operator)
    {
        PrintPrinter printer = selectPrinterByCode(printerCode);
        if (printer == null)
        {
            throw new ServiceException("打印机不存在：" + printerCode);
        }
        printer.setLastHeartbeat(new Date());
        printer.setUpdateBy(operator);
        printer.setGmtModified(new Date());
        return printPrinterMapper.updateById(printer);
    }

    /**
     * 默认打印机全局唯一
     */
    private void clearDefault(Long excludeId)
    {
        LambdaUpdateWrapper<PrintPrinter> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PrintPrinter::getIsDefault, PrintPrinter.DEFAULT_YES)
                .set(PrintPrinter::getIsDefault, PrintPrinter.DEFAULT_NO)
                .set(PrintPrinter::getUpdateBy, SecurityUtils.getUsername())
                .set(PrintPrinter::getGmtModified, new Date());
        if (excludeId != null)
        {
            wrapper.ne(PrintPrinter::getId, excludeId);
        }
        printPrinterMapper.update(null, wrapper);
    }

    private void validate(PrintPrinter printer)
    {
        if (printer == null || StringUtils.isEmpty(printer.getPrinterCode()))
        {
            throw new ServiceException("打印机编码不能为空");
        }
        if (StringUtils.isEmpty(printer.getPrinterName()))
        {
            throw new ServiceException("打印机名称不能为空");
        }
    }

    private PrintPrinter requirePrinter(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("打印机ID不能为空");
        }
        PrintPrinter printer = printPrinterMapper.selectById(id);
        if (printer == null)
        {
            throw new ServiceException("打印机不存在或已删除");
        }
        return printer;
    }

    private void touch(PrintPrinter printer)
    {
        printer.setUpdateBy(SecurityUtils.getUsername());
        printer.setGmtModified(new Date());
    }
}
