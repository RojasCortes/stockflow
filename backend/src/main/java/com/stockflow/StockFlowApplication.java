package com.stockflow;

import java.util.Locale;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class StockFlowApplication {

    public static void main(String[] args) {
        // Clients choose the language with Accept-Language; the server machine's own language must not leak in.
        Locale.setDefault(Locale.ENGLISH);
        SpringApplication.run(StockFlowApplication.class, args);
    }
}
