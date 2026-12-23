package com.example.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RestTemplateConfigTest {

    @Test
    void javaToAiRequestsCarrySharedServiceToken() {
        RestTemplate restTemplate = new RestTemplateConfig().restTemplate("test-service-token");
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo("http://ai.test/api/classify-ticket"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-AI-Service-Token", "test-service-token"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        restTemplate.postForEntity("http://ai.test/api/classify-ticket", "{}", String.class);
        server.verify();
    }
}
