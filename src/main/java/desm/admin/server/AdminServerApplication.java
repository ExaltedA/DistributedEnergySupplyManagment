package desm.admin.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AdminServerApplication {
    public static void main(String[] args) {
        System.out.println("Admin Server starting...");
        SpringApplication.run(AdminServerApplication.class, args);
        System.out.println("Admin Server started at http://localhost:8080");
    }
}
