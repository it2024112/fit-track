package gr.hua.fittrack.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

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
                .build();
    }
}