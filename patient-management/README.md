# Building and testing Medylink

Run commands from `patient-management/`. For the Docker-only path and API examples, see the [project README](../README.md). For implementation details, see the [build guide](BUILD_GUIDE.md).

## Build once and run the tested JARs

Install a JDK 21, Python 3, Docker with Compose v2 and Node.js 22 for CDK synthesis. Use the checked-in Maven wrapper or Maven 3.9. On Windows use `patient-service\mvnw.cmd`. The reactor builds the five applications and infrastructure. Live HTTP tests run separately.

```sh
./patient-service/mvnw -B clean verify
python3 init-env.py
docker compose -f compose.yaml -f compose.prebuilt.yaml build
docker compose up -d --no-build
python3 smoke.py --compose
./patient-service/mvnw -f integration-tests/pom.xml test
docker compose down
```

Skip environment generation if `.env` exists. Rebuild the images after changing a JAR. The prebuilt override copies each module’s executable JAR into a non-root runtime. The plain `docker compose build` path uses each service’s multi-stage Dockerfile.

## Service boundaries

| Component | Internal ports | Data and responsibilities |
|---|---|---|
| api-gateway | 4004 | Routes, bearer validation, OpenAPI paths |
| auth-service | 4005 | BCrypt login and ten-hour signed JWTs, separate users database |
| patient-service | 4000 | Patient CRUD and registration orchestration |
| billing-service | 4001, 9001 | Simulated unary gRPC call on 9001 |
| analytics-service | 4002 | Consumes patient creation events |
| kafka | 9092, 9093, 9094 | Single broker and controller, topic patient |
| patient-service-db, auth-service-db | 5432 each | Separate persistent PostgreSQL volumes |

Compose publishes only the gateway and the Kafka development listener on loopback. Use `docker compose -f compose.yaml -f debug.yaml up -d` only for local database or gRPC inspection. The H2 profile is for standalone patient development. Full registration still requires billing and Kafka.

## Troubleshooting

- Run `docker compose ps -a` and `docker compose logs --tail=100 SERVICE`. Gateway readiness alone does not test downstream connections.
- A 401 means the bearer token is invalid or absent. Sign in again after rotating the signing key. A 503 on patient routes can indicate authentication is unreachable.
- A billing failure may leave the patient stored before the client sees a 5xx. Check the list and the logs before retrying. Kafka sends are asynchronous and lack a durable outbox.
- The SQL fixtures insert missing demo rows on startup. Deleting a fixture is temporary. The smoke test uses a unique synthetic record and prints its email for recovery after a failure.
- Keep both copies of each Protobuf contract identical. CI checks for drift. Generated sources, Maven output, CDK output and local secrets stay outside Git.

## LocalStack exercise

```sh
cd infrastructure
../patient-service/mvnw clean compile exec:java
```

Inspect `cdk.out/localstack.template.json`. The [emulator instructions](BUILD_GUIDE.md#p19) cover plan support, ports, image names, broker discovery and the load balancer. Use the deployment script only with a disposable, activated LocalStack instance. It targets localhost on port 4566. Never deploy this demo template to a real AWS account.
