package com.pm.tests;

import java.util.*;
import java.util.concurrent.*;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import org.junit.jupiter.api.*;

class PatientIntegrationTest {
    @BeforeAll static void setup() {
        RestAssured.baseURI = System.getProperty("baseUrl","http://localhost:4004");
    }
    private Response login() {
        return given().contentType("application/json")
            .body(Map.of("email","testuser@test.com","password","password123")).post("/auth/login");
    }

    @Test void listsPatientsForAuthenticatedUser() {
        String token = login().then().statusCode(200).extract().path("token");
        given().auth().oauth2(token).get("/api/patients").then().statusCode(200)
            .body("$",instanceOf(List.class));
    }
    @Test void rejectsMissingAndBadTokens() {
        given().get("/api/patients").then().statusCode(401);
        given().header("Authorization","Bearer invalid").get("/api/patients").then().statusCode(401);
    }

    @Test void concurrentRegistrationsReturnOneSuccessAndThreeClientErrors() throws Exception {
        String token = login().then().statusCode(200).extract().path("token");
        String path = "/api/patients";
        var patient = Map.of("email", UUID.randomUUID() + "@example.com", "name", "Concurrent Demo",
            "address", "Demo Street", "dateOfBirth", "1990-01-01", "registeredDate", "2025-01-01");
        var start = new CyclicBarrier(4);
        Callable<Response> register = () -> {
            start.await(15, TimeUnit.SECONDS);
            return given().auth().oauth2(token).contentType("application/json").body(patient).post(path);
        };
        List<Response> responses = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(4)) {
            for (var future : pool.invokeAll(Collections.nCopies(4, register))) {
                responses.add(future.get());
            }
            Assertions.assertEquals(List.of(200, 400, 400, 400),
                responses.stream().map(Response::statusCode).sorted().toList());
            responses.stream().filter(r -> r.statusCode() == 400).forEach(r ->
                r.then().body("message", equalTo("Email address already exists")));
        } finally {
            for (Response response : responses) {
                if (response.statusCode() == 200) {
                    String id = response.path("id");
                    given().auth().oauth2(token).delete(path + "/" + id).then().statusCode(204);
                }
            }
        }
    }
}
