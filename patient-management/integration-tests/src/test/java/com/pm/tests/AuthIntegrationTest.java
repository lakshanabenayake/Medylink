package com.pm.tests;

import java.util.*;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import org.junit.jupiter.api.*;

class AuthIntegrationTest {
    @BeforeAll static void setup() {
        RestAssured.baseURI = System.getProperty("baseUrl","http://localhost:4004");
    }
    private Response login() {
        return given().contentType("application/json")
            .body(Map.of("email","testuser@test.com","password","password123")).post("/auth/login");
    }

    @Test void returnsValidToken() {
        login().then().statusCode(200).body("token",not(isEmptyOrNullString()));
    }
    @Test void rejectsIncorrectCredentials() {
        given().contentType("application/json")
            .body(Map.of("email","unknown@example.com","password","wrong-password"))
            .post("/auth/login").then().statusCode(401);
    }
}
