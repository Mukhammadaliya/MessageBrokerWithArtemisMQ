# MessageBroker

A message queueing service using Apache Artemis that handles requests and forwards them to the main application.

## Tech Stack

- Java 21
- Maven
- Spring Boot
- RocksDB
- Apache Artemis

## How to Run

### Prerequisites

- Java 21 or higher
- Maven 3.8+
- Apache Artemis (see [Artemis Setup](docs/3.%20Artemis%20setup%20note.md))

### Configuration
To run you need an `application.yaml` file. You can use the provided `application.yaml.template` file as a starting point:
1. Copy `application.yaml.template` to application.yaml.
2. Modify `application.yaml` as needed for your environment (e.g., Artemis connection settings, port configurations).

### Build

```bash
mvn clean install
```

### Run

```bash
mvn spring-boot:run
```

Or using the JAR file:

```bash
java -jar target/messagebroker.jar
```

## How to Use

1. **Send a request**

   Send HTTP requests to the message broker's API endpoints (refer to [API Documentation](docs/4.%20API%20documentation.md)).

2. **Apache Artemis Console**

   Access the Apache Artemis console at `http://localhost:8161/console` using credentials from your setup.

## Testing

Run tests using:

```bash
mvn test
```

## Documentation

- [API Documentation](docs/4.%20API%20documentation.md)
- [Artemis Setup Note](docs/3.%20Artemis%20setup%20note.md)