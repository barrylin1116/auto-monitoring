package com.twfhclife.autoreport.config;

import lombok.RequiredArgsConstructor;
import org.apache.http.Header;
import org.apache.http.HttpHost;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.message.BasicHeader;
import org.apache.http.nio.conn.ssl.SSLIOSessionStrategy;
import org.apache.http.ssl.SSLContextBuilder;
import org.apache.http.ssl.TrustStrategy;
import org.opensearch.client.RestClient;
import org.opensearch.client.RestClientBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import javax.net.ssl.SSLContext;
import java.nio.charset.StandardCharsets;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;


@Configuration
@RequiredArgsConstructor
public class OpenSearchConfig {

    @Value("${opensearch.host}")
    private String host;

    @Value("${opensearch.port}")
    private int port;

    @Value("${opensearch.username:}")
    private String username;

    @Value("${opensearch.password:}")
    private String password;

    @Value("${opensearch.schema:http}")
    private String schema;

    @Bean(destroyMethod = "close")
    public RestClient openSearchRestClient() throws Exception {
        RestClientBuilder builder = RestClient.builder(new HttpHost(host, port, schema));
        if (StringUtils.hasText(username)) {
            String token = Base64.getEncoder().encodeToString(
                    (username + ":" + password).getBytes(StandardCharsets.UTF_8));
            builder.setDefaultHeaders(new Header[]{
                    new BasicHeader("Authorization", "Basic " + token)});
        }

        if ("https".equals(schema)) {
            //忽略https驗證
            SSLContext sslContext = SSLContextBuilder.create()
                    .loadTrustMaterial(null, (chain, authType) -> true)
                    .build();
            SSLIOSessionStrategy sessionStrategy = new SSLIOSessionStrategy(
                    sslContext,
                    NoopHostnameVerifier.INSTANCE // 关键：跳过主机名校验
            );
            builder.setHttpClientConfigCallback((httpClientBuilder) -> httpClientBuilder.setSSLStrategy(sessionStrategy));
        }
        return builder.build();
    }
}
