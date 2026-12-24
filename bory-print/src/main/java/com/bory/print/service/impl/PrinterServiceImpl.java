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
import com.bory.print.domain.Printer;
import com.bory.print.mapper.PrinterMapper;
import com.bory.print.service.IPrinterService;

/**
 * 打印机 服务实现
 *
 * @author bory
 */
@Service
public class PrinterServiceImpl implements IPrinterService
{
    @Autowired
    private PrinterMapper printPrinterMapper;

    @Override
    public IPage<Printer> selectPrinterPage(Page<Printer> page, Printer query)
    {
        LambdaQueryWrapper<Printer> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(query.getPrinterCode()), Printer::getPrinterCode, query.getPrinterCode());
        wrapper.like(StringUtils.isNotEmpty(query.getPrinterName()), Printer::getPrinterName, query.getPrinterName());
        wrapper.eq(StringUtils.isNotEmpty(query.getConnectionType()), Printer::getConnectionType, query.getConnectionType());
        wrapper.eq(StringUtils.isNotEmpty(query.getStatus()), Printer::getStatus, query.getStatus());
        wrapper.orderByDesc(Printer::getIsDefault).orderByAsc(Printer::getPrinterCode);
        return printPrinterMapper.selectPage(page, wrapper);
    }

    @Override
    public List<Printer> selectEnabledPrinters()
    {
        LambdaQueryWrapper<Printer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Printer::getStatus, Printer.STATUS_ENABLED)
                .orderByDesc(Printer::getIsDefault)
                .orderByAsc(Printer::getPrinterCode);
        return printPrinterMapper.selectList(wrapper);
    }

    @Override
    public Printer selectPrinterByCode(String printerCode)
    {
        LambdaQueryWrapper<Printer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Printer::getPrinterCode, printerCode).last("LIMIT 1");
        return printPrinterMapper.selectOne(wrapper);
    }

    @Override
    public List<Printer> selectByAgent(String agentCode)
    {
        LambdaQueryWrapper<Printer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Printer::getAgentCode, agentCode)
                .eq(Printer::getStatus, Printer.STATUS_ENABLED)
                .orderByAsc(Printer::getPrinterCode);
        return printPrinterMapper.selectList(wrapper);
    }

    @Override
    public Printer selectPrinterById(Long id)
    {
        return printPrinterMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int createPrinter(Printer printer)
    {
        validate(printer);
        if (selectPrinterByCode(printer.getPrinterCode()) != null)
        {
            throw new ServiceException("打印机编码「" + printer.getPrinterCode() + "」已存在");
        }
        printer.setId(null);
        printer.setStatus(StringUtils.isEmpty(printer.getStatus()) ? Printer.STATUS_ENABLED : printer.getStatus());
        printer.setIsDefault(Printer.DEFAULT_YES.equals(printer.getIsDefault())
                ? Printer.DEFAULT_YES : Printer.DEFAULT_NO);
        printer.setDelFlag(0);
        printer.setCreateBy(SecurityUtils.getUsername());
        printer.setUpdateBy(SecurityUtils.getUsername());
        if (Printer.DEFAULT_YES.equals(printer.getIsDefault()))
        {
            clearDefault(null);
        }
        return printPrinterMapper.insert(printer);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updatePrinter(Printer printer)
    {
        Printer existing = requirePrinter(printer.getId());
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
        existing.setIsDefault(Printer.DEFAULT_YES.equals(printer.getIsDefault())
                ? Printer.DEFAULT_YES : Printer.DEFAULT_NO);
        existing.setRemark(printer.getRemark());
        if (Printer.DEFAULT_YES.equals(existing.getIsDefault()))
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
        Printer printer = selectPrinterByCode(printerCode);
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
        LambdaUpdateWrapper<Printer> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(Printer::getIsDefault, Printer.DEFAULT_YES)
                .set(Printer::getIsDefault, Printer.DEFAULT_NO)
                .set(Printer::getUpdateBy, SecurityUtils.getUsername())
                .set(Printer::getGmtModified, new Date());
        if (excludeId != null)
        {
            wrapper.ne(Printer::getId, excludeId);
        }
        printPrinterMapper.update(null, wrapper);
    }

    private void validate(Printer printer)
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

    private Printer requirePrinter(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("打印机ID不能为空");
        }
        Printer printer = printPrinterMapper.selectById(id);
        if (printer == null)
        {
            throw new ServiceException("打印机不存在或已删除");
        }
        return printer;
    }

    private void touch(Printer printer)
    {
        printer.setUpdateBy(SecurityUtils.getUsername());
        printer.setGmtModified(new Date());
    }
}
