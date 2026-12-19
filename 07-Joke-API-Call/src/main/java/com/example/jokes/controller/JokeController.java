package com.example.jokes.controller;

import com.example.jokes.dto.JokeResponse;
import com.example.jokes.service.JokeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jokes")
public class JokeController {

    private final JokeService jokeService;

    public JokeController(JokeService jokeService) {
        this.jokeService = jokeService;
    }

    @GetMapping("/programming")
    public JokeResponse getProgrammingJoke() {
        return jokeService.getProgrammingJoke();
    }
}
