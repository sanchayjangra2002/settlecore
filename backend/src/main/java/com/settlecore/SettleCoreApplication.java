package com.settlecore;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
@SpringBootApplication @EnableScheduling
public class SettleCoreApplication {
  public static void main(String[] args){ SpringApplication.run(SettleCoreApplication.class,args); }
}
