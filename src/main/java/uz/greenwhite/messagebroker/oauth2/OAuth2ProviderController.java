package uz.greenwhite.messagebroker.oauth2;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/artemis/api/v1/oauth2-provider")
@RequiredArgsConstructor
public class OAuth2ProviderController {
    private final OAuth2ProviderService oAuth2ProviderService;

    @GetMapping("/info")
    public ResponseEntity<?> getInformation() {
        var result = oAuth2ProviderService.getInformation();
        return ResponseEntity.ok(result);
    }
}
