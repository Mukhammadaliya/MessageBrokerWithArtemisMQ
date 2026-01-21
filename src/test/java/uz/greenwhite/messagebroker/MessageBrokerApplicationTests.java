package uz.greenwhite.messagebroker;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Import(TestConfig.class)
@ActiveProfiles("test")
public class MessageBrokerApplicationTests {

    @Test
    void contextLoads() {
    }
}
