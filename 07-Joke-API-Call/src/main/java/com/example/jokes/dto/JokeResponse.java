package com.example.jokes.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record JokeResponse(
        boolean error,
        String category,
        String type,
        String joke,
        String setup,
        String delivery,
        Integer id,
        String lang
) {
}
