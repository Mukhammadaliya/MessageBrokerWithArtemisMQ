package uz.greenwhite.messagebroker.util;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;
import java.util.List;
import java.util.LinkedHashMap;

public class HttpUtil {
    public static Map<String, String> headersToMap(HttpServletRequest request, List<String> allowedHeaders) {
        Map<String, String> headers = new LinkedHashMap<>();

        allowedHeaders.forEach(name -> {
            String value = request.getHeader(name);
            if (value != null) headers.put(name, value);
        });

        return headers;
    }

    public static boolean is2xxSuccessful(int status) {
        return status >= 200 && status < 300;
    }
}
