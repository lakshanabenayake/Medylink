# Medylink

Medylink is a Java 21 backend for registering and managing synthetic patients. Clients sign in through a Spring Cloud Gateway. Each registration saves a patient in PostgreSQL, calls a simulated billing service over gRPC, then publishes a Protobuf event for a Kafka analytics consumer.

**Use an isolated development machine and synthetic data only.** The shared demo account can access every patient. Billing returns a fixed response. Analytics logs the patient ID. This repository contains the backend and example HTTP requests.

## Run locally

Install Docker with Compose v2 and Python 3. The default build compiles Java inside Docker.

```sh
git clone https://github.com/lakshanabenayake/Medylink.git
cd Medylink/patient-management
python3 init-env.py
docker compose config -q
docker compose up -d --build
docker compose ps -a
```

Generate `.env` once. Reuse it with existing database volumes. Wait for the five services to start and the topic initializer to exit with code 0. Run `python3 smoke.py` for the HTTP checks. Use `python3 smoke.py --compose` to wait for startup, check both downstream logs and restart the patient service and database during the test. Stop with `docker compose down` to keep the database volumes.

## Try the API

The gateway listens on [localhost:4004](http://localhost:4004/ready). The [HTTP request collection](patient-management/api-requests/workflow.http) walks through login and CRUD.

```sh
curl -sS http://localhost:4004/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"testuser@test.com","password":"password123"}'
```

Use the returned token as `Authorization: Bearer <token>` on protected requests.

| Method | Gateway path | Expected result |
|---|---|---|
| POST | `/auth/login` | 200 with a JWT, 401 for incorrect credentials |
| GET | `/auth/validate` | 200 for a valid token, otherwise 401 |
| GET | `/api/patients` | 200 with a list, initially 15 records |
| POST | `/api/patients` | 200 with the created patient |
| PUT | `/api/patients/{id}` | 200 with updated fields |
| DELETE | `/api/patients/{id}` | 204 with no body |
| GET | `/api-docs/patients`, `/api-docs/auth` | OpenAPI JSON |

Patient writes require name, email, address and date of birth. Creation also requires a registration date. Use ISO dates such as `1999-03-08`. The original registration date stays private and immutable on update. Duplicate email and invalid fields return 400. Patient routes require a valid token and return 503 if validation is unavailable.

## Development

- [Build, test and troubleshoot](patient-management/README.md)
- [Architecture and implementation guide](patient-management/BUILD_GUIDE.md)
- [Verification results and limitations](patient-management/VERIFICATION.md)
- [Continuous integration](.github/workflows/verify.yml)

The implementation follows the supplied build kit’s Spring Boot 3.4.1 and Spring Cloud 2024.0.0 versions. Review and upgrade dependencies before considering deployment. Real records require access controls, transport security, auditing, privacy review, migrations, backup and recovery procedures.
