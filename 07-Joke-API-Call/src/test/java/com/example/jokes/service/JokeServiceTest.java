package com.example.jokes.service;

import com.example.jokes.dto.JokeResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class JokeServiceTest {

    private MockRestServiceServer mockServer;
    private JokeService jokeService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://v2.jokeapi.dev");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        jokeService = new JokeService(builder.build());
    }

    @Test
    void returnsSingleProgrammingJoke() {
        String json = """
                {
                  "error": false,
                  "category": "Programming",
                  "type": "single",
                  "joke": "There are 10 types of people in the world.",
                  "flags": { "nsfw": false },
                  "id": 12,
                  "safe": true,
                  "lang": "en"
                }
                """;

        mockServer.expect(requestTo("https://v2.jokeapi.dev/joke/Programming"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        JokeResponse response = jokeService.getProgrammingJoke();

        mockServer.verify();
        assertThat(response.error()).isFalse();
        assertThat(response.category()).isEqualTo("Programming");
        assertThat(response.type()).isEqualTo("single");
        assertThat(response.joke()).isEqualTo("There are 10 types of people in the world.");
        assertThat(response.setup()).isNull();
        assertThat(response.delivery()).isNull();
        assertThat(response.id()).isEqualTo(12);
        assertThat(response.lang()).isEqualTo("en");
    }

    @Test
    void returnsTwoPartProgrammingJoke() {
        String json = """
                {
                  "error": false,
                  "category": "Programming",
                  "type": "twopart",
                  "setup": "Why do Java developers wear glasses?",
                  "delivery": "Because they don't C#.",
                  "id": 58,
                  "lang": "en"
                }
                """;

        mockServer.expect(requestTo("https://v2.jokeapi.dev/joke/Programming"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        JokeResponse response = jokeService.getProgrammingJoke();

        mockServer.verify();
        assertThat(response.error()).isFalse();
        assertThat(response.category()).isEqualTo("Programming");
        assertThat(response.type()).isEqualTo("twopart");
        assertThat(response.joke()).isNull();
        assertThat(response.setup()).isEqualTo("Why do Java developers wear glasses?");
        assertThat(response.delivery()).isEqualTo("Because they don't C#.");
        assertThat(response.id()).isEqualTo(58);
        assertThat(response.lang()).isEqualTo("en");
    }
}
