package gr.hua.fittrack.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.slf4j.MDC;

import java.net.http.HttpClient;

// Ο HTTP client με τον οποίο το FitTrack καλεί τη Sessions Service
@Configuration
@EnableConfigurationProperties(SessionsProperties.class)
public class SessionsClientConfig {

    @Bean
    public RestClient sessionsRestClient(SessionsProperties props) {
        // connect timeout: πόσο περιμένουμε να σηκώσει η υπηρεσία
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(props.connectTimeout())
                .build();

        // read timeout: πόσο περιμένουμε την απάντηση
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(props.readTimeout());

        return RestClient.builder()
                .baseUrl(props.baseUrl())
                // σε ΚΑΘΕ κλήση στέλνουμε το token (η υπηρεσία απαντά 401 χωρίς αυτό)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiToken())
                .requestFactory(requestFactory)
                // Α6: σε κάθε κλήση στέλνουμε και το correlation ID του αιτήματος,
                // για να φαίνεται το ίδιο ID και στα logs της Sessions Service
                .requestInterceptor((request, body, execution) -> {
                    String id = MDC.get(CorrelationIdFilter.MDC_KEY);
                    if (id != null) {
                        request.getHeaders().set(CorrelationIdFilter.HEADER, id);
                    }
                    return execution.execute(request, body);
                })
                .build();

    }
}