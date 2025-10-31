# Medylink - Patient Management System

A microservices-based patient management system built with Spring Boot for healthcare applications.

## 🏗️ Architecture

This is a microservices application consisting of:

- **patient-service**: Microservice for managing patient data and records

## 📋 Prerequisites

- Java 17 or higher
- Maven 3.6+
- PostgreSQL 12+ (for production)
- H2 Database (for development/testing)

## 🚀 Getting Started

### Clone the repository

```bash
git clone https://github.com/your-username/medylink.git
cd medylink
```

### Patient Service

#### Build the service

```bash
cd patient-management/patient-service
mvn clean install
```

#### Run the service

```bash
mvn spring-boot:run
```

The service will start on `http://localhost:8080`

## 🛠️ Technology Stack

- **Framework**: Spring Boot 3.5.7
- **Language**: Java 17
- **Build Tool**: Maven
- **Database**: PostgreSQL (Production), H2 (Development)
- **ORM**: Spring Data JPA
- **Validation**: Spring Validation

## 📦 Project Structure

```
medylink/
├── patient-management/
│   └── patient-service/          # Patient management microservice
│       ├── src/
│       │   ├── main/
│       │   │   ├── java/
│       │   │   │   └── com/pm/patientservice/
│       │   │   │       ├── model/
│       │   │   │       └── PatientServiceApplication.java
│       │   │   └── resources/
│       │   │       ├── application.properties
│       │   │       └── data.sql
│       │   └── test/
│       └── pom.xml
└── README.md
```

## 🔧 Configuration

### Database Configuration

The application uses H2 for development. Update `application.properties` for PostgreSQL:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/patient_db
spring.datasource.username=your_username
spring.datasource.password=your_password
spring.jpa.hibernate.ddl-auto=update
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect
```

## 🧪 Testing

Run tests for the service:

```bash
cd patient-management/patient-service
mvn test
```

## 📝 API Documentation

API documentation will be available at:
- Swagger UI: `http://localhost:8080/swagger-ui.html` (if configured)
- API Docs: `http://localhost:8080/v3/api-docs`

## 🤝 Contributing

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

## 📄 License

This project is licensed under the MIT License - see the LICENSE file for details.

## 👥 Authors

- Your Name - Initial work

## 🐛 Known Issues

- None at the moment

## 📧 Contact

For questions or support, please open an issue or contact: [your-email@example.com]

## 🗓️ Roadmap

- [ ] Add API Gateway
- [ ] Implement Service Discovery (Eureka)
- [ ] Add Authentication Service
- [ ] Implement Circuit Breaker pattern (Resilience4j)
- [ ] Add Docker support
- [ ] Implement CI/CD pipeline
- [ ] Add more microservices (Appointment, Doctor, etc.)
- [ ] Implement message queuing (RabbitMQ/Kafka)
