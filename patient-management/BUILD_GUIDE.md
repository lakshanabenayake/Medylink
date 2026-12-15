<a id="p1"></a>

# Patient management system
## A developer’s guide to building and testing the microservices

Build a backend that lets an authenticated client register, list, update and delete patients. Follow one registration from the gateway to PostgreSQL, through a synchronous billing call and into an asynchronous analytics consumer.

```mermaid
flowchart TD
    C[Client] --> G[Gateway]
    G -->|Login and validation| A[Auth]
    A --> U[(Users)]
    G -->|Authorized request| P[Patient]
    P --> D[(Patients)]
    P -->|gRPC| B[Billing]
    P -.-> K[Kafka]
    K -.-> L[Analytics]
```

> **Start with synthetic data.** This project demonstrates a distributed backend. It has a simulated billing response, a logging consumer and a shared demo login. Keep it isolated from real patients, public networks and production credentials.

**Source and scope**  ·  Based on the supplied 146,948-word course transcript and cross-checked against Chris Blakely’s course repository. The companion project is an independent implementation for this guide.

<a id="p2"></a>

# How to use this guide

The **course** describes what the instructor builds. The **kit** supplies independent Java source, configuration and tests for the same workflow. **Extensions** describe changes to consider separately. A page reference points to a full step, including its verification criteria.

| Build stage | PDF pages |
|---|---|
| [Run the system and trace a registration](#p3) | 03–04 |
| [Create the Maven modules and generate contracts](#p5) | 05–06 |
| [Build patient CRUD, validation and persistence](#p7) | 07–09 |
| [Set up Docker, billing and Kafka](#p10) | 10–13 |
| [Configure the gateway, login and token checks](#p14) | 14–16 |
| [Exercise the API and run integration tests](#p17) | 17–18 |
| [Synthesize and deploy the LocalStack environment](#p19) | 19–22 |
| [Troubleshoot failures and verify completion](#p23) | 23–24 |
| [Trace the transcript and check original sources](#p25) | 25–26 |


### Choose a starting point

- **Run the system first.** Clone Medylink and enter the patient-management directory, follow page 3 and use the patient ID printed by the smoke test to check both downstream services.
- **Build it yourself.** Create the modules on page 5. Complete the patient service against H2 before introducing Docker, gRPC and Kafka. Add the gateway and auth next. Compare each step with the matching source folder.
- **Reproduce the deployment exercise.** Finish the local tests before starting the emulator. The deployment uses a local AWS simulation. A live AWS deployment requires a separate design review.

> **Medylink verification**  ·  See the [verification record](VERIFICATION.md) for executed checks and limitations. The [developer README](README.md) includes the Maven reactor and prebuilt image path.

<a id="p3"></a>

# First run with Docker Compose

Install Docker Desktop with Linux containers and Compose v2, plus Python 3. Open a terminal in the extracted `patient-management` directory containing `compose.yaml`. On Windows use PowerShell and `py -3` in place of `python` if needed. The Docker builds supply Maven and Java.

```sh
docker version
docker compose version
python init-env.py
docker compose config --quiet
docker compose build
docker compose up -d
docker compose ps -a
```

The setup script creates a private `.env` containing a random database password and a Base64 signing key. Run it once. It refuses to overwrite an existing file. Keep it with the database volumes. Pulling images and downloading Maven artifacts requires network access.

### Check the system in stages

1. Expect two healthy PostgreSQL containers and a healthy Kafka broker. The one-time `init-topic` container should exit with code 0. Five Java processes should keep running.
2. Wait for billing to listen on 9001, analytics to join its group and the two database-backed apps to finish seeding. A running gateway alone cannot prove they are ready.
3. Open [the patient specification](http://localhost:4004/api-docs/patients) and [the auth specification](http://localhost:4004/api-docs/auth). Each should contain a JSON `paths` object. Run the workflow.

```sh
python smoke.py
docker compose logs --tail=100 billing-service analytics-service
docker compose logs --tail=100 patient-service
```

The test uses the demo account, creates a unique record, edits it and removes it. Match its UUID in both logs. Allow time for the consumer. A failed run may leave a synthetic row, so retain its printed email for recovery.

> **Stop safely**  ·  `docker compose down` removes the containers and network while keeping the named database volumes. The lab broker has no durable volume. Avoid removing the database volumes unless you intend to erase both databases.

<a id="p4"></a>

# Trace one registration

The caller knows one base URL, `http://localhost:4004`. The gateway chooses a route, checks credentials for protected requests and proxies traffic. The patient service owns the create operation. A billing reply is part of its synchronous path. The analytics consumer can run later.

```mermaid
sequenceDiagram
    participant G as Gateway
    participant A as Auth
    participant P as Patient
    participant B as Billing
    participant K as Kafka
    G->>A: Verify bearer
    A-->>G: 200
    G->>P: Register patient
    P->>P: Save row
    P->>B: CreateBillingAccount
    B-->>P: ACTIVE
    P->>K: Submit PATIENT_CREATED
    P-->>G: 200 plus patient
    Note over K: Analytics consumes independently
```

### What each result proves

| Observable result | What it proves | What still needs checking |
|---|---|---|
| Login returns a token | Auth could look up the user and match a password. | The gateway must validate that token on each protected route. |
| GET returns a list | Routing, token validation and patient reads work. | Billing and Kafka have not been exercised. |
| POST returns 200 | The create path returned after the billing call and event submission attempt. | Check send completion and the consumer log independently. |
| Both logs contain the new ID | The registration reached both downstream services. | The demo has no durable billing ledger or analytics store. |

**Scope limit.** The course uses an HTTP client. A UI, appointment service, notifications, role-based access policy, CI/CD pipeline and automatic scaling are possible follow-ups. There is no patient-by-ID read endpoint in this version.

<a id="p5"></a>

# Create seven independent modules

Install a JDK 21 and Maven 3.9.x for development outside containers. Confirm `java --version` and `mvn -version` both select Java 21. Create an empty IntelliJ project named `patient-management`. Use **New → Module → Spring Boot** for the first five modules, or generate them with [Spring Initializr](https://start.spring.io/). Choose Java, Maven, JAR, group `com.pm` and the artifact names below.

| Module | Root package | Responsibility and entry point |
|---|---|---|
| `patient-service` | `com.pm.patientservice` | Patient REST, JPA, billing client and Kafka producer. HTTP 4000. |
| `billing-service` | `com.pm.billingservice` | gRPC server 9001. Embedded HTTP server 4001. |
| `analytics-service` | `com.pm.analyticsservice` | Kafka listener. Set HTTP 4002 explicitly. |
| `auth-service` | `com.pm.authservice` | User lookup, BCrypt, token issuance and validation. HTTP 4005. |
| `api-gateway` | `com.pm.apigateway` | Reactive Spring Cloud Gateway on 4004. |
| `integration-tests` | `com.pm.tests` | Plain Maven test module under `src/test/java`. |
| `infrastructure` | `com.pm.stack` | Plain Java CDK application with a `LocalStack` main class. |

### Put files where the tools expect them

Each app has a `pom.xml` and `Dockerfile` at its root. Place the `@SpringBootApplication` class above all subpackages in `src/main/java`. Its main method calls `SpringApplication.run`. Put settings and seed SQL in `src/main/resources`. Put contracts in `src/main/proto`.

Import all seven Maven projects independently. There is no parent build at the workspace root. Keep `api-requests` and `grpc-requests` at the top level. Reimport Maven after editing dependencies.

> The original development tools include IntelliJ’s database, Docker, HTTP and Kafka windows. The kit also works as a set of ordinary Maven projects and terminal commands, subject to the verification limits on page 2.

<a id="p6"></a>

# Reproduce the dependency set

Use each kit POM as the exact, editable specification. These are teaching-era version pins. If Initializr only offers a newer generation, use the supplied POM for this exercise. Review compatibility and security updates before reusing any dependency outside the lab.

| Where | Maven coordinates or starter names |
|---|---|
| Five apps | `org.springframework.boot:spring-boot-starter-parent:3.4.1`, Java 21, Boot Maven plugin and starter-test. All except gateway use starter-web. |
| Patient and auth | Boot starter-data-jpa and starter-validation, runtime `org.postgresql:postgresql` and `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.7.0`. Patient also uses runtime `com.h2database:h2`. DevTools is optional. |
| Billing and patient | `io.grpc` artifacts `grpc-netty-shaded`, `grpc-protobuf` and `grpc-stub` 1.69.0. Use `javax.annotation:javax.annotation-api:1.3.2` as provided for generated Java. Only billing needs `net.devh:grpc-server-spring-boot-starter:3.1.0.RELEASE`. |
| Patient and analytics | `org.springframework.kafka:spring-kafka:3.3.0`. All three contract modules use `com.google.protobuf:protobuf-java:4.29.1`. |
| Auth | Boot starter-security and `io.jsonwebtoken` 0.12.6. Compile against `jjwt-api`, with `jjwt-impl` and `jjwt-jackson` at runtime. |
| Gateway | Import `org.springframework.cloud:spring-cloud-dependencies:2024.0.0` as a BOM. Add `spring-cloud-starter-gateway`. Keep MVC out of this reactive module. |
| Test and infrastructure | REST Assured 5.3.0, JUnit Jupiter 5.11.4, Jackson 2.18.2, Surefire 3.5.2. Infrastructure uses `software.amazon.awscdk:aws-cdk-lib:2.178.1`. |

### Generate the contract classes

Register `kr.motd.maven:os-maven-plugin:1.7.1` as a build extension. Configure `org.xolstice.maven.plugins:protobuf-maven-plugin:0.6.1` with `protoc` 4.29.1 and the OS classifier. Bind `compile` for messages. For billing and patient also bind `compile-custom` with `protoc-gen-grpc-java` 1.69.0. Run `mvn clean compile` inside each module. Inspect `target/generated-sources/protobuf` and reimport the generated roots if the IDE misses them.

<a id="p7"></a>

# Model the data and start with H2

Start with `model.Patient`. Map it to `patient` with `@Entity` and `@Table`. Use a no-argument constructor and accessors. Add `@Id` and `@GeneratedValue(strategy=GenerationType.AUTO)` to a UUID field. Map the remaining fields as required columns. Email also needs a database uniqueness constraint.

| Database column | Entity type | Request and response contract |
|---|---|---|
| `id` | UUID primary key | Generate on insert. Return as a string. Use it in PUT and DELETE paths. |
| `name` | String | Nonblank, at most 100 characters. Return it. |
| `email` | String, unique | Nonblank and valid email syntax. Return it. |
| `address` | String | Nonblank. Return it. |
| `date_of_birth` | LocalDate | Required `dateOfBirth` string. Parse and return ISO date only. |
| `registered_date` | LocalDate | Require `registeredDate` on POST. Preserve on PUT. Omit from responses. |

### First development profile

Add the following to `application-h2.properties`. Use the H2 driver and dialect inferred from the URL. Keep the H2 console bound to loopback. Place the initialization properties in the common settings for this lab.

```properties
server.port=4000
server.address=127.0.0.1
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
spring.datasource.url=jdbc:h2:mem:testdb
spring.datasource.username=admin_viewer
spring.datasource.password=password
spring.jpa.hibernate.ddl-auto=update
spring.jpa.defer-datasource-initialization=true
spring.sql.init.mode=always
```

Run `mvn spring-boot:run -Dspring-boot.run.profiles=h2` in patient-service. Visit `http://localhost:4000/h2-console` with the same JDBC URL and credentials. Check `SELECT COUNT(*) FROM patient;`. A fresh seeded database has 15 rows. With the finished kit, use this profile for reads or also run the billing and Kafka dependencies described on page 10.

<a id="p8"></a>

# Build the patient request path

### 1   Separate inputs from stored data

Define `PatientRequestDTO` with the five writable string fields from page 7. Create an empty `dto.validators.CreatePatientValidationGroup` interface. Use Jakarta `@NotBlank`, `@Email` and `@Size(max=100)` on the appropriate fields. Only the registration constraint belongs to the create group.

```java
@NotBlank(groups = CreatePatientValidationGroup.class,
          message = "Registered date is required")
String registeredDate
```

On the POST body use `@Validated({Default.class, CreatePatientValidationGroup.class})`. On PUT use `@Validated(Default.class)`. Import `jakarta.validation.groups.Default`. Use `@RequestBody` on both. The kit uses records for DTOs. The course uses ordinary classes with accessors.

### 2   Map in both directions

`PatientMapper.toModel` creates a patient, parses `registeredDate` using `LocalDate.parse` and applies the four editable properties. `update` parses the birth date and overwrites only name, address, email and birth date. `toDTO` returns the five response fields, converting UUID and birth date to strings. Never serialize the entity directly.

### 3   Use constructor injection

```java
public interface PatientRepository extends JpaRepository<Patient, UUID> {
    boolean existsByEmail(String email);
    boolean existsByEmailAndIdNot(String email, UUID id);
}
```

Inject the repository into `PatientService` and inject that service into `PatientController`. Annotate the controller with `@RestController` and `@RequestMapping("/patients")`. Keep HTTP handling in the controller, business logic in the service and persistence in the repository.

### 4   Seed predictable examples

Place `data.sql` beside the settings. The kit initializes Hibernate first, then inserts 15 synthetic rows with fixed UUIDs using `INSERT … SELECT … WHERE NOT EXISTS` checks on ID or email. The first ID is `123e4567-e89b-12d3-a456-426614174000`. Restarting H2 clears memory. Restarting a persistent database retains edits, but an enabled seed can recreate a deleted fixture.

<a id="p9"></a>

# Implement CRUD and error handling

| Internal route | Service logic | Expected response |
|---|---|---|
| `GET /patients` | `findAll().stream().map(PatientMapper::toDTO).toList()` | 200, root JSON array. Empty is valid. |
| `POST /patients` | Check email, map, save, call billing, submit event, map saved row. Add the last two integrations after the first CRUD test. | 200, new patient with generated ID. |
| `PUT /patients/{id}` | Load by UUID. Check for a different row with this email. Update four fields and save. | 200, updated patient. Registration date stays unchanged. |
| `DELETE /patients/{id}` | Call `deleteById(id)` and return `noContent().build()`. | 204, empty body. No extra existence rule in the course. |

### Preserve the update edge case

Calling `existsByEmail` on update finds the current patient and rejects a name-only edit. Use `existsByEmailAndIdNot(input.email(), id)` instead. A database unique index remains necessary because two parallel POST requests can both pass the initial check. A production implementation should translate the specific unique constraint violation to a stable error.

### Centralize the error responses

Use `@RestControllerAdvice` or `@ControllerAdvice` with `ResponseEntity`. For `MethodArgumentNotValidException` iterate over `getBindingResult().getFieldErrors()` and map field names to validation messages. Log a short warning for a business exception and avoid request bodies.

| Rejected request | Response body with HTTP 400 |
|---|---|
| Missing email or registration date | `{"email":"Email is required"}` or `{"registeredDate":"Registered date is required"}` |
| `EmailAlreadyExistsException` | `{"message":"Email address already exists"}` |
| `PatientNotFoundException` in PUT | `{"message":"Patient not found"}` |
| Invalid calendar date, kit addition | `{"message":"Use a valid ISO date (yyyy-MM-dd)"}` |

The course uses 200 on creation and 400 on a missing update target. Retain these codes when reproducing its clients. Switching to 201, 404 or 409 would change the contract.

<a id="p10"></a>

# Replace H2 with PostgreSQL

The course configures individual containers in IntelliJ. The kit expresses those settings in `compose.yaml`. One named network provides DNS by service name. Separate volumes mount at `/var/lib/postgresql/data` on PostgreSQL 17. Each database receives `POSTGRES_DB=db`, `POSTGRES_USER=admin_user` and `POSTGRES_PASSWORD` from the private environment file.

| Resource | Container address | Host access in the kit |
|---|---|---|
| Patient database | `patient-service-db:5432` | Debug override on 5000 |
| Auth database | `auth-service-db:5432` | Debug override on 5001 |
| Billing | `billing-service:4001` and `:9001` | Debug override on the same ports |
| Patient, auth, analytics | `patient-service:4000`, `auth-service:4005`, `analytics-service:4002` | Internal only |
| Kafka | `kafka:9092`, controller 9093 | Loopback 9094 for tools |
| Gateway | `api-gateway:4004` | Loopback 4004 for clients |

### Build one image per service

Start the build stage with `maven:3.9.9-eclipse-temurin-21`, set `WORKDIR /app`, copy the POM and cache `mvn -B dependency:go-offline`. Copy `src` and run `mvn -B clean package`. In the Java 21 runtime stage copy the runnable jar, expose the appropriate ports and start `java -jar app.jar`. The kit uses a Temurin JRE and a non-root process. Rebuild after code changes.

### Connect and inspect

Set `SPRING_DATASOURCE_URL` to `jdbc:postgresql://patient-service-db:5432/db` for patient and substitute `auth-service-db` for auth. Supply `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`. Keep the H2 profile off. From the project root, the following starts dependencies for host-side debugging. Stop the full stack first if necessary.

```sh
docker compose -f compose.yaml -f debug.yaml up -d \
  patient-service-db auth-service-db billing-service kafka init-topic
docker compose exec patient-service-db psql -U admin_user -d db \
  -c 'SELECT count(*) FROM patient;'
```

The table appears after the patient application initializes the database. A host JVM must use `localhost:5000`, `localhost:9001` and `localhost:9094`. Inside a container, `localhost` refers to that container.

<a id="p11"></a>

# Implement the unary billing RPC

Put identical copies of `billing_service.proto` in billing and patient under `src/main/proto`. Generate classes using page 6. The Java package affects generated class names. There is no Protobuf package prefix on the wire for this RPC.

```proto
syntax = "proto3";
option java_package = "billing";
option java_multiple_files = true;

message BillingRequest {
  string patientId = 1;
  string name = 2;
  string email = 3;
}
message BillingResponse {
  string accountId = 1;
  string status = 2;
}
service BillingService {
  rpc CreateBillingAccount(BillingRequest) returns (BillingResponse);
}
```

### Server in billing-service

Set `server.port=4001` and `grpc.server.port=9001`. Annotate `BillingGrpcService` with `@GrpcService` and extend `BillingServiceGrpc.BillingServiceImplBase`. Override `createBillingAccount(BillingRequest, StreamObserver<BillingResponse>)`. Log the synthetic patient ID, send one response with `onNext` and finish with `onCompleted()`.

Return `{"accountId":"12345","status":"ACTIVE"}` for every call. The constant demonstrates a response. There is no account table, invoice calculation or financial transaction.

### Client in patient-service

Build one `ManagedChannel` using `billing.service.address` and `billing.service.grpc.port`, defaulting to localhost and 9001. Compose supplies `BILLING_SERVICE_ADDRESS=billing-service` and `BILLING_SERVICE_GRPC_PORT=9001`. Use plaintext only inside this lab. Create a blocking stub, send the saved ID, name and email and wait for its reply. The kit adds a ten-second deadline and closes the channel on shutdown.

**Check.** With the debug override active, run `grpc-requests/billing-service/create.http` in IntelliJ. Its target is `GRPC localhost:9001/BillingService/CreateBillingAccount`. Confirm the constant response, then submit a patient via REST and match the returned UUID in the billing log.

<a id="p12"></a>

# Connect the producer and consumer

Use a single broker in KRaft mode with broker and controller roles. The course uses a Bitnami image with `KAFKA_CFG_*` properties. The kit pins `apache/kafka:3.9.1` and uses the corresponding `KAFKA_*` properties. Keep the listener names, advertised addresses, protocol map, node ID and controller quorum internally consistent.

### Demonstrate the broker independently

Start Kafka and `init-topic`. The latter runs `kafka-topics.sh --create --if-not-exists` for topic `patient` with one partition and replication factor one. From the host, connect IntelliJ’s Kafka tool to `localhost:9094`. For a manual producer/consumer round trip, create a disposable `probe` topic, select a string key and Base64 bytes, listen first and publish a test value. Reserve `patient` for valid messages.

```proto
syntax = "proto3";
package patient.events;
option java_multiple_files = true;

message PatientEvent {
  string patientId = 1;
  string name = 2;
  string email = 3;
  string event_type = 4;
}
```

### Producer in patient-service

Copy the event contract to analytics as well. Set `SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092` on both services. Configure `spring.kafka.producer.key-serializer` and `value-serializer` with the full names of `StringSerializer` and `ByteArraySerializer` under `org.apache.kafka.common.serialization`.

Inject `KafkaTemplate<String, byte[]>`. After the billing reply, build a `PatientEvent` from the saved row. Call `setEventType("PATIENT_CREATED")` and send `kafka.send("patient", id, event.toByteArray())`. The patient UUID string is the Kafka record key.

> **Check delivery.** Catch immediate send errors and inspect the returned future with `whenComplete`. A 200 response cannot guarantee that Kafka acknowledged the record. Base64 in a viewer is only a representation of the serialized bytes. Decode with the generated Protobuf class locally.

<a id="p13"></a>

# Consume events and handle failures

In analytics set `server.port=4002`. Under `spring.kafka.consumer` choose `key-deserializer` and `value-deserializer` with the fully qualified Kafka classes `StringDeserializer` and `ByteArrayDeserializer`. Mark the listener class `@Service`.

```java
@KafkaListener(topics="patient", groupId="analytics-service")
public void consumeEvent(byte[] bytes) {
    try {
        var event = PatientEvent.parseFrom(bytes);
        // Verify event type and ID before processing.
    } catch (InvalidProtocolBufferException ex) {
        // Record a decoding failure without logging the payload.
    }
}
```

The kit checks type and ID, then logs `PATIENT_CREATED patientId=…`. A new group begins at the earliest available offset. Existing groups normally resume from committed offsets. Consumers in the same group share partitions. A second independent service would use its own group to receive the same events.

### Reason about partial success

| Failure point | Visible effect | Recovery or extension |
|---|---|---|
| Validation or duplicate check | 400 before any create side effect. | Correct the request. Look up an existing email before retrying. |
| Database save succeeds, billing fails | The caller may see 5xx. A patient can already exist. Kafka send is skipped. | Inspect the row and billing logs. Reconcile by patient ID. Make a real billing operation idempotent. |
| Producer fails later | The row and simulated billing reply can exist without an analytics event. | Check the completion log. A durable outbox and retry worker would close the database-to-broker gap. |
| Analytics is offline | A retained record may be processed when the group resumes. | Restart analytics before broker data expires. Check offsets and ID. |
| Malformed message | The lab logs and skips it. | A real consumer needs a deliberate quarantine, retry and alert policy. |

**Contract discipline.** Keep both copies of each schema byte-for-byte equal. Preserve field numbers when evolving them. A shared, versioned contract artifact is an optional replacement for the duplicated files.

<a id="p14"></a>

# Route through a single entry point

Create the reactive gateway with `application.yml` in resources. Configure `server.port` as 4004. Each entry in `spring.cloud.gateway.routes` needs an ID, an internal URI, a predicate and any rewrite or validation filters. While developing routing alone, add `JwtValidation` only after its class exists.

| External path | Destination | Transformation |
|---|---|---|
| `/auth/**` | `http://auth-service:4005` | `StripPrefix=1`. Login and validation have no patient filter. |
| `/api/patients/**` | `http://patient-service:4000` | `StripPrefix=1`, then `JwtValidation`. Keep ID suffixes. |
| `/api-docs/patients` | Patient service | `RewritePath` to `/v3/api-docs` |
| `/api-docs/auth` | Auth service | `RewritePath` to `/v3/api-docs` |

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: patients
          uri: http://patient-service:4000
          predicates:
            - Path=/api/patients/**
          filters:
            - StripPrefix=1
            - JwtValidation
```

For example, the gateway receives `PUT /api/patients/{id}` and forwards `PUT /patients/{id}` to port 4000. The prefix filter removes exactly one segment. Match the case of `Path`, `StripPrefix` and `RewritePath`. The kit contains the full four-rule file.

### Publish API specifications

Use `@Tag` on the patient controller and `@Operation(summary=…)` on CRUD, login and validation methods. Springdoc generates JSON. Open the two gateway documentation URLs and inspect operations and schemas in a local Swagger viewer. These descriptions use service paths, so a client generator needs gateway prefixes. The course leaves the documents open. Restrict them before any public exposure.

After integration, remove host bindings for 4000 and 4005. Check that direct requests fail and the gateway still works. The kit exposes only 4004 and the local Kafka tool listener by default.

<a id="p15"></a>

# Verify a password and issue a token

The authentication database is separate from the patient database. A staff user signs in using an email and password. A patient record does not create a login account.

| `users` column | Constraint and purpose |
|---|---|
| `id` | Generated UUID primary key. Use `@Table(name="users")` to avoid the reserved name `user`. |
| `email` | Required and unique. Lookup key for `Optional<User> findByEmail(String email)`. |
| `password` | Required BCrypt hash. Never return this field from an API. |
| `role` | Required string. The single seeded user has `ADMIN`. |

### Build the login chain

1. Seed `testuser@test.com` with the BCrypt hash of `password123` and a fixed ID. Use an ID or email existence guard. These credentials are public fixtures for the isolated lab.
2. Map `POST /login` to `AuthController`. Add a `LoginRequestDTO` with nonblank valid email and nonblank password of at least eight characters. The kit adds `@Valid` to enforce these constraints and returns 400 on a malformed request.
3. Inject `AuthService`, `UserService` and `UserRepository` in order. Retrieve the optional user by email. Filter using `passwordEncoder.matches(raw, storedHash)`. Map a match to a signed token. Return 401 for a well-formed request with unknown user or wrong password.
4. Return a `LoginResponseDTO` with a single `token` string and status 200. Never write this value to an application log.

### Configure Spring Security

Register a `BCryptPasswordEncoder` and `SecurityFilterChain`. The course permits requests inside auth. The kit uses a stateless chain, allows the implemented login, validation, error and documentation paths, and denies the rest. Its CSRF setting assumes an API using explicit bearer headers without cookie-based credentials. Revisit it for any browser-managed login.

> **Role boundary**  ·  A signed role claim alone does not enforce permissions. Any accepted token can use all four patient operations in this exercise. No role or ownership check has been implemented.

<a id="p16"></a>

# Validate every protected request

### Sign and verify in auth-service

Declare `JwtUtil` as a Spring component. Read `JWT_SECRET` through `jwt.secret`, decode Base64 and create a `SecretKey` with `Keys.hmacShaKeyFor`. The kit generates 32 random bytes for HS256. Use the same key across instances. Rotating it invalidates tokens signed with the old key in this implementation.

```java
var now = Instant.now();
String token = Jwts.builder().subject(email).claim("role", role)
    .issuedAt(Date.from(now))
    .expiration(Date.from(now.plusSeconds(36000)))
    .signWith(key).compact();
var claims = Jwts.parser().verifyWith(key).build()
    .parseSignedClaims(token).getPayload();
```

The ten-hour lifetime is a course convenience. Treat tokens as credentials. Their payload can be read without a key. Check the signature and expiry before trusting claims. Catch `JwtException` and `IllegalArgumentException`. Do not paste tokens into public decoders.

### Guard the route in api-gateway

1. Implement `JwtValidationGatewayFilterFactory` as a `@Component` extending `AbstractGatewayFilterFactory<Object>`. Its short YAML name is `JwtValidation`. Inject `WebClient.Builder` and `AUTH_SERVICE_URL=http://auth-service:4005`.
2. Read the first `Authorization` header. Reject missing, incorrectly prefixed or blank values immediately. Expect `Bearer`, one space and the token.
3. Call `GET /validate` on auth with the full header. Auth removes the first seven characters and verifies the token. It returns an empty 200 or 401. The kit makes the header optional at binding time so a missing header also returns 401.
4. Continue with `chain.filter(exchange)` only on 200. Convert a validator 401 to client 401. The course uses a custom exception handler for `WebClientResponseException.Unauthorized`. The kit handles status directly with `exchangeToMono` and returns 503 on timeout or service failure.

**Regression check.** A fabricated bearer value must produce 401 without exposing patient data. An unhandled WebClient exception can turn this case into 500. Keep login outside the filter to avoid requiring a token to obtain one.

<a id="p17"></a>

# Exercise the public API

Use `api-requests/workflow.http` in IntelliJ, or reproduce these requests in Postman. Set the base URL to `http://localhost:4004`. For every JSON body, set `Content-Type: application/json`. Use a new synthetic email for each successful creation.

### Sign in and check the token

```http
POST /auth/login
Content-Type: application/json

{"email":"testuser@test.com","password":"password123"}

> {% client.global.set("token", response.body.token); %}
```

Expect `{"token":"…"}`. The final line is an IntelliJ response handler. In other clients store the returned token privately. Send `GET /auth/validate` and then `GET /api/patients` with `Authorization: Bearer {{token}}`. Expect an empty 200 and then a JSON array.

### Create, edit and delete

```http
POST /api/patients
Authorization: Bearer {{token}}
Content-Type: application/json

{
  "name": "Demo Patient",
  "email": "walkthrough-01@example.com",
  "address": "1 Demo Road",
  "dateOfBirth": "1999-03-08",
  "registeredDate": "2025-01-01"
}
```

Expect 200. Save the returned `id`. Check the four editable fields and the absence of `registeredDate`. Match that ID in the billing and analytics logs. Repeat POST unchanged to verify a 400 duplicate.

Send `PUT /api/patients/{{id}}` with the same header and body, omit `registeredDate` and change the name to `Updated Demo`. Expect 200 with the same ID and email. Then send `DELETE /api/patients/{{id}}` with the bearer header only. Expect 204 and no body. A fresh GET must exclude that ID.

> If login works but patient access fails, check that the client saved the token from the same environment and used exactly one `Bearer ` prefix. Sign in again after switching stacks.

<a id="p18"></a>

# Automate the acceptance checks

Run the test module from the project root while the services are running. The tests interact only through the gateway. Maven must use Java 21. The kit pins Surefire to discover JUnit 5 tests and adds Jackson for JSON request serialization.

```sh
mvn -f integration-tests/pom.xml test
python smoke.py
```

In each test class, set `RestAssured.baseURI` in `@BeforeAll`. Arrange a payload, act with `given().when()` and assert with `then()`. The patient test signs in independently, extracts `token` and sends the bearer header. Assert the response as a root list. There is no enclosing `patients` property.

| Test or manual exercise | Expected evidence |
|---|---|
| AuthIntegrationTest | Correct credentials yield 200 with a nonempty token. Invalid credentials yield 401. |
| PatientIntegrationTest | Login followed by GET returns 200 and an array. Missing and fabricated tokens return 401. Four concurrent registrations for one email return one 200 and three 400 responses. |
| `smoke.py` | Checks both specifications, token validation, CRUD, duplicate email, missing registration and deletion. Match the printed ID to both downstream logs, or use `python3 smoke.py --compose` to check automatically and test restart persistence. |
| Validation boundary | Test a 100-character name and then 101, blank address, invalid email, impossible birth date and malformed UUID. Only valid inputs pass. |
| Update boundary | An unchanged email succeeds. A different patient’s email fails. A missing UUID returns the course’s 400. A supplied registration change must leave the database value intact. |
| Token boundary | Test an expired or altered signature. Expect 401. Simulate expiry with a short test lifetime in an isolated test profile. |
| Persistence | Add an unseeded row, restart the containers without removing volumes and check the row. Clean it up through DELETE. |

### Reproduce a failed integration test

Stop just `auth-service` in the isolated lab and rerun the tests. Expect login tests to fail until `docker compose start auth-service` completes. Repeat with `patient-service`. Login should still work while patient reads fail. Restore service and rerun. Missing dependencies can produce different 5xx codes depending on where the connection fails.

Unit tests isolate mapping and business rules. Contract tests verify wire formats. This suite exercises HTTP integration. Browser-based end-to-end, load and security tests remain separate work.

<a id="p19"></a>

# Prepare the emulated AWS environment

The course’s second environment runs the same application images behind an Application Load Balancer (ALB). The gateway is still the Spring application. No separate AWS API Gateway resource is required. RDS replaces the two database containers and MSK replaces the local Kafka broker.

### Check prerequisites before deployment

Install AWS CLI v2, a supported Node.js runtime for CDK, JDK 21, Maven and Bash. Windows users can use Git Bash. Check the LocalStack plan and activation requirements for CloudFormation, ECS, ELBv2, RDS, MSK, Secrets Manager, Logs and related networking APIs. The recording’s license and supported features can change. The local Compose build stands on its own.

Start Docker. Launch a LocalStack instance through its desktop application or supported CLI. Keep the auth token in private settings. Enable the Docker integration required to run ECS tasks. Use disposable local credentials in a separate shell. Keep every AWS command pointed at the emulator.

```sh
aws --version
node --version
export AWS_ACCESS_KEY_ID=test AWS_SECRET_ACCESS_KEY=test
export AWS_DEFAULT_REGION=us-east-1 AWS_PAGER=""
unset AWS_PROFILE AWS_SESSION_TOKEN
localaws() { aws --endpoint-url http://localhost:4566 "$@"; }
localaws cloudformation list-stacks
localaws lambda list-functions
```

An empty list is fine on a fresh emulator. If a service is unavailable, inspect licensing and startup logs before proceeding. The Lambda call is the course’s connectivity probe. No Lambda function belongs to this project.

### Prepare the images

From the project root run `docker compose build`, then `docker compose down` to free local ports. Keep the images. Check `docker image ls` for all five services with tag `latest`. The equivalent per-service command is `docker build -t billing-service:latest ./billing-service`. Repeat with the other names. Configure the emulator to use the same Docker daemon and locally built images.

> **Local use only.** The stack uses disposable storage, plain HTTP and emulator-specific hostnames. Keep real cloud credentials out of this shell. Substituting a live account can incur costs and expose incomplete access controls.

<a id="p20"></a>

# Synthesize the infrastructure

Open `infrastructure/src/main/java/com/pm/stack/LocalStack.java`. The constructor is the resource inventory. The `main` method creates a CDK `App`, selects `./cdk.out` with `AppProps`, creates the stack named `localstack` with a `BootstraplessSynthesizer` and runs `app.synth()`. The standalone Java SDK used in the recording is unnecessary for these constructs.

| Build order | Course configuration and kit implementation |
|---|---|
| 1. Network | Create `PatientManagementVPC` with `maxAzs(2)`. Inspect generated public and private subnets and route tables. Availability zones belong to a region. |
| 2. Databases | Create two PostgreSQL 17.2 RDS instances, burstable T2 micro, 20 GiB each, generated `admin_user` credentials and lab-only destroy policy. The kit uses `authdb` and `patientdb` for initial database names. |
| 3. Readiness | Course defines two Route 53 TCP checks against database ports every 30 seconds with threshold 3. See the warning below. |
| 4. Kafka | Define `CfnCluster`, Kafka 2.8.0, one `kafka.m5.xlarge` broker, private subnet IDs and default AZ distribution. Treat this as a course emulator setting. Check version and broker-count constraints locally. |
| 5. Compute | Create `PatientManagementCluster` in the VPC with default Cloud Map namespace `patient-management.local`. A namespace alone does not register each service. |
| 6. Workloads | Create four internal Fargate services and one load-balanced gateway. Connect database endpoints and broker addresses at runtime. |

### Verify the generated template

```sh
cd infrastructure
mvn clean compile exec:java
ls cdk.out/localstack.template.json
```

Inspect resources for two databases, one MSK cluster, one ECS cluster, five task definitions, five services and an ALB. Synthesis writes a template. Deployment is a separate action.

> **Readiness correction.** Creating a health check resource does not wait for a passing probe. Public Route 53 checkers cannot directly test a private RDS endpoint. The kit omits those checks, orders database resources before dependent services and configures a connection startup timeout. Verify actual SQL connectivity separately.

<a id="p21"></a>

# Connect ECS tasks and the load balancer

Each Fargate task definition describes a container, its resources and settings. Each service manages a desired task count. The kit uses 256 CPU units and 512 MiB per task, TCP ports mapped one-to-one, one task per service and no public IP for internal tasks. Inspect memory and startup time if the JVM exits unexpectedly.

| Image | Ports and dependencies | Runtime configuration |
|---|---|---|
| `auth-service` | 4005, auth RDS | JDBC settings and `JWT_SECRET` supplied via a local parameter. |
| `billing-service` | 4001 and 9001 | No database. Keep gRPC on 9001. |
| `analytics-service` | 4002, MSK | `SPRING_KAFKA_BOOTSTRAP_SERVERS`. Subscribe to `patient`. |
| `patient-service` | 4000, patient RDS, billing and MSK | Set the same brokers, billing host `host.docker.internal` and port 9001. |
| `api-gateway` | 4004 behind the ALB | `SPRING_PROFILES_ACTIVE=prod` and `AUTH_SERVICE_URL=http://host.docker.internal:4005`. |

### Configure shared task options

- Derive JDBC URLs from the RDS host, port and matching database name. Resolve the password from the generated secret. Set `SPRING_DATASOURCE_HIKARI_INITIALIZATION_FAIL_TIMEOUT=60000`. The lab uses Hibernate update and SQL initialization. Real workloads need controlled migrations and runtime secret injection.
- Attach AWS logs with group `/ecs/<service>`, a stream prefix equal to the image name, one-day retention and a lab-only destroy policy. Attach the container to its task before constructing the service.
- In `application-prod.yml` replace both service hosts in all four routes with `host.docker.internal`. Keep paths, rewrites and ports unchanged. This profile is for the emulator. Check the task ports actually bind to the host and resolve from the gateway container.
- Use `ApplicationLoadBalancedFargateService` for the gateway. Set desired count 1 and a 60-second grace period. The kit specifies listener 4004, target 4004 and `/ready` as a minimal HTTP liveness probe. It returns 200 without testing dependencies.

The emulator parameters are visible to local processes and task inspection. Use disposable values. A functioning host alias and emulated port mappings are prerequisites for this routing strategy.

<a id="p22"></a>

# Deploy, inspect and retest

From `infrastructure`, after synthesis, invoke the supplied script. It uses the private lab key from `../.env` and stops on command failures. The script deliberately leaves any existing stack in place. Its effective deployment name is `patient-management`.

```sh
bash localstack-deploy.sh
localaws cloudformation describe-stacks --stack-name patient-management \
  --query 'Stacks[0].Outputs'
localaws elbv2 describe-load-balancers \
  --query 'LoadBalancers[].DNSName' --output text
localaws ecs list-clusters
localaws rds describe-db-instances
localaws kafka list-clusters
```

Use the `localaws` shell function from page 19. The script runs `cloudformation deploy` against `http://localhost:4566` with `cdk.out/localstack.template.json`. Inspect the resource browser and ECS task logs. When multiple load balancers exist, prefer the stack’s `GatewayDns` output.

### Check discovery and Kafka before writing data

Use the `KafkaArn` output with `localaws kafka get-bootstrap-brokers --cluster-arn "$ARN"` after setting `ARN`. The course tries `localhost.localstack.cloud` ports 4510, 4511 and 4512. These can vary. Use an advertised broker reachable from the tasks and the correct transport. A host loopback address inside a task normally points to the task itself.

For a different plaintext address, export `BROKERS` with the actual reachable host and port and rerun the script if stack updates are supported. If only TLS is available, configure the Kafka clients and trust settings first. Check the `patient` topic exists on MSK. Create it with a compatible Kafka CLI if automatic topic creation is unavailable. The Compose initializer runs only in the first environment.

### Repeat the same client workflow

```sh
DNS=$(localaws cloudformation describe-stacks --stack-name patient-management \
  --query "Stacks[0].Outputs[?OutputKey=='GatewayDns'].OutputValue | [0]" \
  --output text)
cd ..
export BASE_URL="http://$DNS:4004"
python smoke.py
mvn -f integration-tests/pom.xml test -DbaseUrl="$BASE_URL"
```

Check DNS and the actual listener before running the tests. Sign in again, list patients and match a new ID in the billing and analytics task logs. A successful CloudFormation status alone cannot establish this.

<a id="p23"></a>

# Diagnose a failed checkpoint

Begin with the first failed dependency. Inspect `docker compose ps -a` and `docker compose logs --tail=120 <service>`. Substitute the exact service name from page 5. Rebuild edited images using `docker compose up -d --build`.

| Symptom | Inspect and correct |
|---|---|
| Maven cannot resolve a generated type | Check `src/main/proto`, filename, OS classifier and plugin goals. Run `mvn clean compile`. Inspect both generated directories and reimport Maven. Avoid editing `target`. |
| H2 console unavailable or seeds missing | Activate `h2`, use the matching JDBC URL and enable the console. Check `data.sql` location, `SPRING_SQL_INIT_MODE=always` and schema creation order. |
| PostgreSQL rejects credentials | Check service DNS, port 5432, DB name and existing volume credentials. Changing initialization variables will not rewrite a previously initialized user. |
| gRPC unavailable | Verify billing started on 9001, not its HTTP port. Compare both schemas and confirm the client host from inside the patient network. |
| Kafka reports no resolvable bootstrap URLs | Start the broker first. Confirm `kafka:9092` inside Compose and `localhost:9094` on the host. Check advertised listeners. |
| No analytics record | Check send completion, exact topic, group offsets, listener logs, byte-array deserialization and schema identity. Generate a fresh event after subscription. |
| Route factory missing or 404 | Match capitalization and the `JwtValidationGatewayFilterFactory` suffix. Confirm the active profile and `http://` in each URI. |
| Login works, patient call returns 401 or 503 | Check header syntax, signature, expiry and auth service reachability. Test `/auth/validate` independently. Distinguish rejection from a broken validator. |
| Boot context test cannot start | Supply isolated test properties or mocks for the database, key and auth URL. The recording removes generated tests. Preserve useful coverage instead. |
| CDK fails or tasks restart | Check Node and Java, stream prefix, memory, credentials, database endpoints and ALB probe. Inspect stack events, then task logs and the emulator logs. |

**Slow first POST.** The first Kafka metadata lookup or gRPC connection can take time. Before repeating a timed-out POST, search the list by email. A response timeout does not establish that the write failed.

<a id="p24"></a>

# Recover safely and decide when to stop

### Refresh an emulated deployment

Rebuild changed images, synthesize again and review the new template. An unchanged image tag may leave existing tasks running the previous image. Check the task revision and container creation time. Prefer unique image tags or a deliberate service refresh.

The recording adds a delete command before every deploy to work around emulator update failures. The kit keeps deletion separate. The following is only for a disposable local stack after you have checked the target and saved any data you need. It can remove both databases and logs.

```sh
localaws cloudformation describe-stack-events --stack-name patient-management
# Optional destructive reset of this emulator stack only
localaws cloudformation delete-stack --stack-name patient-management
localaws cloudformation wait stack-delete-complete --stack-name patient-management
```

Use the page 19 function, which explicitly targets localhost. If the stack is stuck, inspect the failing resource in the LocalStack resource browser and review logs. Recreating the emulator container is a last resort that may affect unrelated local resources. Recheck the auth token, ports and mounts before any recreation.

### Completion checklist

- [ ] A fresh lab starts with 15 patients and one synthetic admin. The API responds through 4004 and internal patient and auth ports remain unpublished.
- [ ] Invalid tokens fail closed. CRUD, field validation, duplicate handling, unchanged email and immutable registration date pass.
- [ ] A new patient UUID appears in both downstream logs. Duplicates and rejected writes do not generate new events.
- [ ] Both OpenAPI documents load. Maven tests and the HTTP smoke test pass independently. A persistent test row survives a restart.
- [ ] For the deployment exercise, the CDK template synthesizes, the emulator creates the intended resources and the ALB workflow produces matching evidence.

### Before handling any real records

Treat this as an educational backend. Review authorization, privacy obligations, retention, audit logging, transport encryption, database migrations, secret rotation, backup restoration and dependency support. Minimize event fields and logs. A real billing process also needs durable storage, idempotency, reconciliation and tested failure recovery. Validate network policy and capacity independently of emulator behavior.

<a id="p25"></a>

# Where each decision came from

The uploaded transcript is continuous text without timestamps. The following approximate word positions use whitespace-separated words, starting at 1. They locate the original discussion when filenames and numbers are distorted by speech recognition.

| Transcript words | What the guide retains |
|---|---|
| 1–5,500 | Tools, Java 21, layered architecture, module setup and development sequence. |
| 5,501–16,600 | Patient, H2, SQL fixtures, repository, injection, mapper and list endpoint. |
| 16,601–34,700 | Create, exceptions, update validation groups, self-email bug, delete and Swagger. |
| 34,701–42,800 | Docker build stages, PostgreSQL, mapped ports, volumes and seed troubleshooting. |
| 42,801–58,000 | Billing contract, generated stubs, server, test request and blocking client. |
| 58,001–74,000 | Broker, topic, Protobuf producer, consumer and analytics verification. |
| 74,001–79,000 | Reactive gateway routing, prefix removal, documentation and port isolation. |
| 79,001–107,800 | User database, BCrypt, JWT, validation, gateway filter and unauthorized response fix. |
| 107,801–115,700 | Test types, independent REST Assured tests and service outage demonstrations. |
| 115,701–124,000 | AWS concepts, LocalStack setup, CLI configuration, CDK app and synthesis. |
| 124,001–139,600 | VPC, RDS, probes, MSK, ECS, logging, task dependencies and load balancing. |
| 139,601–146,948 | Fresh images, gateway profile, deployment, retesting, cleanup and future features. |

### Resolve conflicting values

Use gRPC 9001 from the billing server, client default and CDK stack. The course README also mentions 9005. Set `server.port=4002` explicitly in analytics because publishing a Docker port does not change Spring’s listening port. Use topic `patient` and group `analytics-service` even where the discussion mentions notifications. Keep producer serializers distinct from consumer deserializers.

The kit corrects the auth documentation URI in the emulator profile, uses fresh synthetic fixtures, normalizes several dependency pins and adds explicit tests. The dev-only database checks and the deployment reset differ from the recording as explained on pages 20 and 24.

<a id="p26"></a>

# Source files and further checks

### Primary material

**User-provided transcript**  ·  `Pasted text(20261215-212622).txt`. The transcript defines the project scope, build order, developer workflow and demonstrations. Some dependency blocks, SQL and configuration are only referred to as on-screen snippets.

**Chris Blakely, Code Jackal**  ·  [Course video](https://www.youtube.com/watch?v=tseqdcFfTUY) and [public companion repository](https://github.com/chrisblakely01/java-spring-microservices). Use the following source locations to compare the recording with the implementation. Repository contents may evolve.

| Topic | Original source |
|---|---|
| Patient mapping and seed | [Patient service](https://github.com/chrisblakely01/java-spring-microservices/tree/main/patient-service/src/main) and [sample fixture script](https://github.com/chrisblakely01/java-spring-microservices/blob/main/patient-service/src/main/resources/data.sql) |
| gRPC and event fields | [Billing contract](https://github.com/chrisblakely01/java-spring-microservices/blob/main/billing-service/src/main/proto/billing_service.proto), [billing ports](https://github.com/chrisblakely01/java-spring-microservices/blob/main/billing-service/src/main/resources/application.properties) and [patient event](https://github.com/chrisblakely01/java-spring-microservices/blob/main/patient-service/src/main/proto/patient_event.proto) |
| Authentication and routing | [Auth source](https://github.com/chrisblakely01/java-spring-microservices/tree/main/auth-service/src/main), [gateway settings](https://github.com/chrisblakely01/java-spring-microservices/tree/main/api-gateway/src/main/resources) and [integration tests](https://github.com/chrisblakely01/java-spring-microservices/tree/main/integration-tests) |
| Emulated stack | [CDK stack definition](https://github.com/chrisblakely01/java-spring-microservices/blob/main/infrastructure/src/main/java/com/pm/stack/LocalStack.java) and [original deployment script](https://github.com/chrisblakely01/java-spring-microservices/blob/main/infrastructure/localstack-deploy.sh) |

### Platform references

- [Apache Kafka Docker images](https://kafka.apache.org/39/getting-started/docker/) and [Spring Kafka send results](https://docs.spring.io/spring-kafka/reference/kafka/sending-messages.html) explain the kit’s broker and asynchronous completion check.
- [JJWT signing keys](https://github.com/jwtk/jjwt#secret-keys) and [Spring Security CSRF guidance](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) cover key strength and the authentication assumptions.
- [CDK prerequisites](https://docs.aws.amazon.com/cdk/v2/guide/prerequisites.html), [RDS settings](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_CreateDBInstance.Settings.html) and [private endpoint health checks](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/health-checks-private-endpoints.html) explain the deployment caveats.
- [LocalStack activation](https://docs.localstack.cloud/aws/getting-started/auth-token/), [plans](https://docs.localstack.cloud/aws/licensing/), [ECS](https://docs.localstack.cloud/aws/services/ecs/) and [MSK broker discovery](https://docs.localstack.cloud/aws/services/kafka/) should be checked against the installed version.

**How to use the companion files.** The ZIP contains the editable guide, project modules, Docker definitions, request examples, smoke test and CDK source. Keep the generated `.env` out of Git and avoid distributing locally generated credentials.
