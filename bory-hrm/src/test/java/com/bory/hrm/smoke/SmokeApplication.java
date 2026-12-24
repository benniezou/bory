package com.bory.hrm.smoke;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.bory.hrm.smoke.mapper")
public class SmokeApplication
{
}
