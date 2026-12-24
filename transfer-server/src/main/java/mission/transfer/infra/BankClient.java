package mission.transfer.infra;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class BankClient {

    private final RestClient restClient;

    public BankClient(
            @Value("${bank.url}") String url,
            @Value("${bank.read-timeout}") Duration readTimeout
    ) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(1))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
    }

    public DepositResult deposit(String transferId, String toAccount, long amount) {
        try {
            restClient.post()
                    .uri("/bank/deposits")
                    .body(Map.of("transferId", transferId, "toAccount", toAccount, "amount", amount))
                    .retrieve()
                    .toBodilessEntity();
            return DepositResult.SUCCESS;
        } catch (HttpClientErrorException e) {
            // 은행이 거절(4xx)로 응답했다. 입금되지 않은 것이 확실하다
            return DepositResult.REJECTED;
        } catch (RestClientException e) {
            // 타임아웃·연결 실패 등 입금 여부를 알 수 없다.
            // 은행은 같은 이체 번호도 걸러주지 않으므로(비멱등) 다시 보내지 않는다 — 이중 입금 위험
            return DepositResult.UNKNOWN;
        }
    }

    // 이체 번호로 처리 완료된 입금이 있는지 조회한다.
    // 조회가 실패하면 empty — 입금 여부를 모르는 것이므로 호출자는 판단을 보류해야 한다
    public Optional<Boolean> findDeposited(String transferId) {
        try {
            List<?> deposits = restClient.get()
                    .uri("/bank/deposits?transferId={transferId}", transferId)
                    .retrieve()
                    .body(List.class);
            return Optional.of(deposits != null && !deposits.isEmpty());
        } catch (RestClientException e) {
            return Optional.empty();
        }
    }
}