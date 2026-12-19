package com.example.jokes.controller;

import com.example.jokes.dto.JokeResponse;
import com.example.jokes.service.JokeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JokeController.class)
class JokeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JokeService jokeService;

    @Test
    void getProgrammingJokeReturnsOk() throws Exception {
        JokeResponse joke = new JokeResponse(
                false,
                "Programming",
                "single",
                "Debugging is like being the detective in a crime movie where you are also the murderer.",
                null,
                null,
                42,
                "en"
        );
        when(jokeService.getProgrammingJoke()).thenReturn(joke);

        mockMvc.perform(get("/api/jokes/programming"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error").value(false))
                .andExpect(jsonPath("$.category").value("Programming"))
                .andExpect(jsonPath("$.type").value("single"))
                .andExpect(jsonPath("$.joke").value(joke.joke()))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.lang").value("en"));
    }

    @Test
    void upstreamHttpErrorReturnsBadGateway() throws Exception {
        when(jokeService.getProgrammingJoke())
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable"));

        mockMvc.perform(get("/api/jokes/programming"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.error").value("Bad Gateway"))
                .andExpect(jsonPath("$.message").value("Upstream JokeAPI returned HTTP 503"));
    }

    @Test
    void upstreamConnectionErrorReturnsBadGateway() throws Exception {
        when(jokeService.getProgrammingJoke())
                .thenThrow(new ResourceAccessException("Connection timed out"));

        mockMvc.perform(get("/api/jokes/programming"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.error").value("Bad Gateway"));
    }
}
