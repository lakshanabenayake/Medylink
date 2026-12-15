package com.pm.tests;

import java.util.*;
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
}
