package org.example.mscai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class MscaiApplication {

    public static void main(String[] args) {
        SpringApplication.run(MscaiApplication.class, args);
    }

}
