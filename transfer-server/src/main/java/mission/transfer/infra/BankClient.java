package mission.transfer.infra;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class BankClient {

    private final RestClient restClient;
    private final int retryCount;

    public BankClient(
            @Value("${bank.url}") String url,
            @Value("${bank.read-timeout}") Duration readTimeout,
            @Value("${bank.retry-count}") int retryCount
    ) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(1))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
        this.retryCount = retryCount;
    }

    public DepositResult deposit(String transferId, String toAccount, long amount) {
        for (int i = 0; i <= retryCount; i++) {
            try {
                restClient.post()
                        .uri("/bank/deposits")
                        .body(Map.of("transferId", transferId, "toAccount", toAccount, "amount", amount))
                        .retrieve()
                        .toBodilessEntity();
                return DepositResult.SUCCESS;
            } catch (ResourceAccessException e) {
                // 타임아웃이면 다시 보낸다
            } catch (HttpClientErrorException e) {
                // 은행이 거절(4xx)로 응답했다. 입금되지 않은 것이 확실하다
                return DepositResult.REJECTED;
            } catch (RestClientException e) {
                // 응답이 오지 않았거나 해석할 수 없다. 입금 여부를 알 수 없다
                return DepositResult.UNKNOWN;
            }
        }
        return DepositResult.UNKNOWN;
    }
}
