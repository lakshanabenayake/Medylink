# Verification record

The checks below used synthetic fixtures in a disposable environment. The [workflow](../.github/workflows/verify.yml) repeats the build and end-to-end tests on GitHub.

| Check | Observed result |
|---|---|
| Java 21 and Maven 3.9.11 | All five executable applications and the infrastructure module compiled. Both pairs of Protobuf files matched. |
| Patient tests | Two tests passed against H2 with mocked billing and Kafka. They cover validation, side-effect order and count, duplicate create and update, immutable registration, and deletion. |
| JWT tests | Two tests passed for signed, malformed, missing-claim, expired and wrong-key tokens. |
| PostgreSQL 17 and Kafka 3.9.1 | A fresh database pair contained 15 patients and one user. Topic initialization exited successfully. |
| Gateway integration | Four REST Assured tests passed. The Python smoke test also checked both OpenAPI documents, input validation, duplicate registration, unchanged email, update and deletion. |
| Registration trace | Billing and analytics each logged patient ID `29c697d8-8bff-4af6-9661-0f5d212191cf` once. The producer confirmed delivery. |
| Persistence | The edited record survived restarting PostgreSQL and the patient service. Delete returned 204 and the final count was 15. |
| Authentication outage | A valid token produced 503 while auth was stopped. The same token worked again after recovery. |
| Infrastructure | CDK synthesis succeeded. Template checks found five ECS services, five log groups, two RDS instances, one MSK cluster, one load balancer and a masked JWT parameter. The deployment shell script passed a syntax check. |

## Scope

The cloud computer uses Docker’s VFS storage driver and ran out of disk during a standard image build. The local end-to-end run used a temporary Compose override with compacted Kafka and PostgreSQL 17 Alpine filesystems, a shared Temurin 21 runtime and read-only Maven JAR mounts. It preserved the application environment, Compose network, gateway, database volumes and Kafka connections. The GitHub workflow exercises the prebuilt image path separately.

No activated LocalStack instance was available. Emulator deployment, managed broker endpoints and ALB traffic remain unverified. The billing response is simulated. Authorization is shared across the demo login. These tests do not establish production suitability.
