package com.example.jokes.service;

import com.example.jokes.dto.JokeResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class JokeService {

    private final RestClient jokeRestClient;

    public JokeService(RestClient jokeRestClient) {
        this.jokeRestClient = jokeRestClient;
    }

    public JokeResponse getProgrammingJoke() {
        return jokeRestClient.get()
                .uri("/joke/Programming")
                .retrieve()
                .body(JokeResponse.class);
    }
}
