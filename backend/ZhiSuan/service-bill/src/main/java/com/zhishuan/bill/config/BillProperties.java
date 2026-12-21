package com.zhishuan.bill.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "zhishuan")
public class BillProperties {

    private long registerGiftCents = 600L;

    public long getRegisterGiftCents() { return registerGiftCents; }
    public void setRegisterGiftCents(long registerGiftCents) { this.registerGiftCents = registerGiftCents; }
}
