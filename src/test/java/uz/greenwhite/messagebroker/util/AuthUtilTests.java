package uz.greenwhite.messagebroker.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class AuthUtilTests {
    @Test
    void testUsernamePasswordNotNull() {
        final String prefix = "Basic ";

        String code = AuthUtil.generateBasicAuth("user404", "not_found");
        
        Assertions.assertTrue(code.startsWith(prefix));
        Assertions.assertTrue(code.length() > prefix.length());
    }

    @Test
    void testNullParameters() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> AuthUtil.generateBasicAuth(null, null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> AuthUtil.generateBasicAuth("user404", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> AuthUtil.generateBasicAuth(null, "not_found"));
    }
}
