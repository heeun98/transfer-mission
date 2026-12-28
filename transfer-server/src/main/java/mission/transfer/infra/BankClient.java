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

    public enum DepositResult { SUCCESS, REJECTED, UNKNOWN }

    public DepositResult deposit(String transferId, String toAccount, long amount) {
        for (int i = 0; i <= retryCount; i++) {
            try {
                var response = restClient.post()
                        .uri("/bank/deposits")
                        .body(Map.of("transferId", transferId, "toAccount", toAccount, "amount", amount))
                        .retrieve()
                        .toBodilessEntity();
                return response.getStatusCode().is2xxSuccessful() ? DepositResult.SUCCESS : DepositResult.UNKNOWN;
            } catch (HttpClientErrorException e) {
                // 재시도 거절만으로 앞선 요청의 미입금을 확정할 수 없다.
                return i == 0 && e.getStatusCode().value() == 422 ? DepositResult.REJECTED : DepositResult.UNKNOWN;
            } catch (ResourceAccessException e) {
                // 타임아웃이면 다시 보낸다
            } catch (RestClientException e) {
                return DepositResult.UNKNOWN;
            }
        }
        return DepositResult.UNKNOWN;
    }
}
