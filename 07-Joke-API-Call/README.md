# 07-Joke-API-Call

A Spring Boot application using `RestClient` to call the external [JokeAPI](https://v2.jokeapi.dev/joke/Programming) endpoint, map the JSON response into a Java record DTO (`JokeResponse`), and expose it via a local REST API.

## Tech Stack

- Java 17
- Spring Boot 3.5.7
- Spring Web (`RestClient`)
- Maven

## Project Structure

```text
src/main/java/com/example/jokes/
├── JokeApiApplication.java
├── config/
│   └── RestClientConfig.java
├── controller/
│   ├── JokeController.java
│   └── GlobalExceptionHandler.java
├── dto/
│   └── JokeResponse.java
└── service/
    └── JokeService.java
```

## Request Flow

`Client -> JokeController -> JokeService -> RestClient -> https://v2.jokeapi.dev/joke/Programming`

## Run

```bash
cd 07-Joke-API-Call
mvn spring-boot:run
```

## Test Endpoint

```http
GET http://localhost:8080/api/jokes/programming
```

### Sample Single Joke Response

```json
{
  "error": false,
  "category": "Programming",
  "type": "single",
  "joke": "...",
  "setup": null,
  "delivery": null,
  "id": 12,
  "lang": "en"
}
```

### Sample Two-Part Joke Response

```json
{
  "error": false,
  "category": "Programming",
  "type": "twopart",
  "joke": null,
  "setup": "Question...",
  "delivery": "Answer...",
  "id": 58,
  "lang": "en"
}
```

## Run Unit Tests

```bash
mvn test
```

## Error Handling

If the external JokeAPI is unreachable or returns an error status, `GlobalExceptionHandler` returns `502 Bad Gateway` with a JSON error payload.
