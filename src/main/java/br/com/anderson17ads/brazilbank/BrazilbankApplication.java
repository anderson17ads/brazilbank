package br.com.anderson17ads.brazilbank;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BrazilbankApplication {
    private static final Logger LOGGER = LoggerFactory.getLogger(BrazilbankApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(BrazilbankApplication.class, args);
        // Through the logger, not System.out: in a container every line must be JSON.
        LOGGER.info("Brazil Bank by Anderson de Souza");
    }

}
