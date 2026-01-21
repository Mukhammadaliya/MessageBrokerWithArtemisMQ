package uz.greenwhite.messagebroker.oauth2;

import java.util.Map;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;

import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@WebMvcTest(OAuth2ProviderController.class)
public class OAuth2ProviderControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OAuth2ProviderService oAuth2ProviderService;

    @Test
    void getInformation() throws Exception {
        String testType1 = "biruni";
        String testType2 = "xxx";
        String testProviderName = "provider";

        Map<String, Object> mockResponse = Map.of(
                "providers", Map.of(testProviderName, testType1),
                "types", List.of(testType1, testType2));
        when(oAuth2ProviderService.getInformation()).thenReturn(mockResponse);

        mockMvc.perform(get("/artemis/api/v1/oauth2-provider/info")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.providers.provider").value(testType1))
                .andExpect(jsonPath("$.types[0]").value(testType1))
                .andExpect(jsonPath("$.types[1]").value(testType2))
                .andExpect(jsonPath("$.types").isArray())
                .andExpect(jsonPath("$.types", hasSize(2)));
    }

    @Test
    void getInformationEmpty() throws Exception {
        Map<String, Object> emptyResponse = Map.of();
        when(oAuth2ProviderService.getInformation()).thenReturn(emptyResponse);

        mockMvc.perform(get("/artemis/api/v1/oauth2-provider/info")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getInformationWithException() throws Exception {
        when(oAuth2ProviderService.getInformation())
                .thenThrow(new RuntimeException("Service error"));

        mockMvc.perform(get("/artemis/api/v1/oauth2-provider/info")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError());
    }
}