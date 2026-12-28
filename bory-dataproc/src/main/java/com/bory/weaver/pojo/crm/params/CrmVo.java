
package com.bory.weaver.pojo.crm.params;

import com.bory.weaver.pojo.crm.params.capital.CrmCapitalEntityVo;
import com.bory.weaver.pojo.crm.params.clue.CrmClueEntityVo;
import com.bory.weaver.pojo.crm.params.contact.CrmContactEntityVo;
import com.bory.weaver.pojo.crm.params.contact.CrmQueryVo;
import com.bory.weaver.pojo.crm.params.customer.CrmCustomerEntityVo;
import com.bory.weaver.pojo.crm.params.order.CrmOrderEntityVo;
import com.bory.weaver.pojo.crm.params.order.vo.PaymentEntity;
import com.bory.weaver.pojo.crm.params.production.CrmProductionEntityVo;
import com.bory.weaver.pojo.crm.params.sale.CrmSaleEntityVo;

import java.io.Serializable;

public class CrmVo
implements Serializable {
    private Long id;
    private Long formId;
    private String accessToken;
    private Long userid;
    private String module;
    private CrmContactEntityVo entity;
    private CrmQueryVo query;
    private CrmCustomerEntityVo customerEntity;
    private CrmClueEntityVo clueEntity;
    private CrmCapitalEntityVo capitalEntity;
    private CrmOrderEntityVo orderEntity;
    private CrmProductionEntityVo productionEntity;
    private CrmSaleEntityVo saleEntity;
    private PaymentEntity paymentEntity;

    public CrmSaleEntityVo getSaleEntity() {
        return this.saleEntity;
    }

    public void setSaleEntity(CrmSaleEntityVo saleEntity) {
        this.saleEntity = saleEntity;
    }

    public PaymentEntity getPaymentEntity() {
        return this.paymentEntity;
    }

    public void setPaymentEntity(PaymentEntity paymentEntity) {
        this.paymentEntity = paymentEntity;
    }

    public CrmProductionEntityVo getProductionEntity() {
        return this.productionEntity;
    }

    public void setProductionEntity(CrmProductionEntityVo productionEntity) {
        this.productionEntity = productionEntity;
    }

    public Long getFormId() {
        return this.formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public CrmClueEntityVo getClueEntity() {
        return this.clueEntity;
    }

    public void setClueEntity(CrmClueEntityVo clueEntity) {
        this.clueEntity = clueEntity;
    }

    public CrmOrderEntityVo getOrderEntity() {
        return this.orderEntity;
    }

    public void setOrderEntity(CrmOrderEntityVo orderEntity) {
        this.orderEntity = orderEntity;
    }

    public CrmCapitalEntityVo getCapitalEntity() {
        return this.capitalEntity;
    }

    public void setCapitalEntity(CrmCapitalEntityVo capitalEntity) {
        this.capitalEntity = capitalEntity;
    }

    public CrmVo() {
    }

    public CrmVo(String accessToken, Long userid, String module, CrmCustomerEntityVo customerEntity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.customerEntity = customerEntity;
    }

    public CrmVo(String accessToken, Long userid, String module, CrmContactEntityVo entity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.entity = entity;
    }

    public CrmVo(String accessToken, Long userid, String module, CrmClueEntityVo entity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.clueEntity = entity;
    }

    public CrmVo(String accessToken, Long userid, String module, CrmCapitalEntityVo entity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.capitalEntity = entity;
    }

    public CrmVo(String accessToken, Long userid, String module, CrmSaleEntityVo entity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.saleEntity = entity;
    }

    public CrmVo(String accessToken, Long userid, String module, CrmOrderEntityVo entity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.orderEntity = entity;
    }

    public CrmVo(String accessToken, Long userid, String module, PaymentEntity entity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.paymentEntity = entity;
    }

    public CrmVo(String accessToken, Long userid, String module, CrmProductionEntityVo entity) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.productionEntity = entity;
    }

    public CrmVo(Long id, String accessToken, Long userid, String module) {
        this.id = id;
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
    }

    public CrmVo(String accessToken, Long userid, String module, CrmQueryVo query) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.module = module;
        this.query = query;
    }

    public CrmCustomerEntityVo getCustomerEntity() {
        return this.customerEntity;
    }

    public void setCustomerEntity(CrmCustomerEntityVo customerEntity) {
        this.customerEntity = customerEntity;
    }

    public CrmQueryVo getQuery() {
        return this.query;
    }

    public void setQuery(CrmQueryVo query) {
        this.query = query;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public CrmContactEntityVo getEntity() {
        return this.entity;
    }

    public void setEntity(CrmContactEntityVo entity) {
        this.entity = entity;
    }
}

