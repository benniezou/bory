package com.bory.gad.affair.mail.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.mail.dto.MailActionRequest;
import com.bory.gad.affair.mail.dto.MailHandoverRequest;
import com.bory.gad.affair.mail.dto.MailQuery;
import com.bory.gad.affair.mail.dto.MailUpsertRequest;
import com.bory.gad.affair.mail.vo.MailDetailVO;
import com.bory.gad.affair.mail.vo.MailHandoverVO;
import com.bory.gad.affair.mail.vo.MailRegisterVO;

import java.util.List;

/** 邮件快递收发登记服务（gad_mail_register / gad_mail_handover）。 */
public interface IMailService {

    IPage<MailRegisterVO> page(MailQuery query);

    MailDetailVO detail(Long companyId, Long id);

    String create(MailUpsertRequest request, String rawKey);

    void update(MailUpsertRequest request, String rawKey);

    void receive(Long companyId, Long id, String rawKey);

    void markNotified(Long companyId, Long id, String rawKey);

    void pickup(Long companyId, Long id, String rawKey);

    void deliver(Long companyId, Long id, String rawKey);

    void returnMail(Long companyId, Long id, MailActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, MailActionRequest request, String rawKey);

    String addHandover(Long companyId, Long id, MailHandoverRequest request, String rawKey);

    List<MailHandoverVO> handovers(Long companyId, Long id);
}
