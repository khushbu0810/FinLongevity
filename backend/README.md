# FinLongevity

**A modular financial-wellness platform for managing customer financial profiles, investments, goals, payments, insurance workflows and financial-longevity projections.**

> **Repository snapshot:** Prepared from the source ZIP supplied on 29 November 2026. This README documents the implementation visible in that snapshot. It does not claim that every endpoint has been runtime-tested or that the application is production-ready.

## 1. Project Overview

FinLongevity is an Angular application supported by independently deployable Spring Boot services. It brings together customer financial information and uses the Financial Engine to produce financial snapshots, financial-health metrics, retirement projections, scenario comparisons and debt-retirement assessments.

### Core Functional Areas

1. Identity and authentication
2. Customer profiles and household financial data
3. Provider and financial-product catalogue
4. Investment records, transactions and valuations
5. Payments and payment-event history
6. Insurance applications and policy records
7. Individual and group financial goals, contributions and analytics
8. Financial analysis, retirement planning and scenario modelling

### Backend Platform

The backend consists of 11 application services and a shared `core` module. The platform uses:

- **Spring Cloud Gateway** as the API entry point for the frontend.
- **Eureka Discovery Server** for service registration and discovery.
- **Spring Cloud Config Server** for centralized application configuration.
- **Apache Kafka** for asynchronous payment-status event communication.

## 2. Technology Stack

| Layer | Technologies identified in the source |
|---|---|
| Backend language | Java 21 |
| Backend framework | Spring Boot 4.1.0 (root dependency management) |
| Service infrastructure | Spring Cloud Gateway, Eureka Discovery, Spring Cloud Config |
| API communication | REST/JSON; synchronous service-to-service REST calls |
| Persistence | Spring Data JPA, Hibernate, MySQL Connector/J |
| Security | Spring Security, BCrypt, signed JWT using JJWT, gateway identity headers |
| Event messaging | Apache Kafka 4.0.1 in the supplied Compose file; Spring Kafka |
| API documentation | Springdoc OpenAPI / Swagger UI |
| Backend operations | Spring Boot Actuator |
| Frontend | Angular 22.2.x, TypeScript 6.0.x, RxJS 7.8.x |
| Frontend rendering | Angular SSR and client hydration |
| Frontend testing | Angular CLI unit-test builder with Vitest dependencies |
| Local infrastructure | Docker Compose for Kafka; MySQL configured as an external local dependency |

> **Dependency alignment:** Individual backend module POMs declare Spring Cloud `2025.1.4`, while the root POM manages `2025.1.2`. Review and standardize the effective dependency versions as part of build hardening.

## 3. Repository Structure

```text
FinLongevity/
├── backend/
│   ├── pom.xml
│   ├── docker-compose.yml
│   ├── start-all.ps1
│   ├── api-gateway/
│   ├── config-server/
│   ├── core/
│   ├── customer-service/
│   ├── eureka-discovery-server/
│   ├── financial-engine-service/
│   ├── goal-service/
│   ├── identity-service/
│   ├── insurance-service/
│   ├── investment-service/
│   ├── payment-service/
│   └── provider-product-service/
└── finlongevity-ui/
    ├── package.json
    ├── angular.json
    └── src/app/
        ├── auth/
        ├── auth-interceptor/
        ├── guard/
        ├── component/
        ├── models/
        └── services/
```

The repository also includes Git metadata and IDE-specific files. Build output and dependency directories are excluded from the application structure shown above.

## 4. Database and Service Ownership

Each business service is configured with its own MySQL schema. This supports service-level ownership of domain data and persistence.

```mermaid
flowchart LR
    ID["Identity Service"] --> DB1[("financial_identity_db")]
    CUS["Customer Service"] --> DB2[("financial_customer_db")]
    CAT["Provider & Product Service"] --> DB3[("financial_provider_db")]
    INV["Investment Service"] --> DB4[("financial_investment_db")]
    PAY["Payment Service"] --> DB5[("financial_payment_db")]
    INS["Insurance Service"] --> DB6[("financial_insurance_db")]
    GOAL["Goal Service"] --> DB7[("financial_goal_db")]
    FE["Financial Engine Service"] --> DB8[("financial_engine_db")]
```


## 5 Component View

```mermaid
flowchart TB
    Browser["Customer browser"] --> UI["Angular 22 application<br/>SSR + hydration"]
    UI -->|HTTP + Bearer JWT| GW["API Gateway :8082"]
    GW -->|JWT signature / expiry validation<br/>identity headers| ID["Identity Service :8080"]
    GW --> CS["Customer Service :8081"]
    GW --> PP["Provider & Product Service :8083"]
    GW --> IS["Investment Service :8084"]
    GW --> PS["Payment Service :8085"]
    GW --> INS["Insurance Service :8086"]
    GW --> GS["Goal Service :8087"]
    GW --> FE["Financial Engine :8088"]

    FE -->|REST read requests| CS
    FE -->|REST read requests| IS
    GS -->|REST create-payment request| PS

    PS -->|PaymentStatusEvent| K[("Kafka: payment-status-events")]
    K --> GS
    K --> IS

    GW -. service discovery .-> EU["Eureka :8010"]
    ID -. registers .-> EU
    CS -. registers .-> EU
    PP -. registers .-> EU
    IS -. registers .-> EU
    PS -. registers .-> EU
    INS -. registers .-> EU
    GS -. registers .-> EU
    FE -. registers .-> EU

    CFG["Config Server :8012"] -. configuration .-> ID
    CFG -. configuration .-> CS
    CFG -. configuration .-> PP
    CFG -. configuration .-> IS
    CFG -. configuration .-> PS
    CFG -. configuration .-> INS
    CFG -. configuration .-> GS
    CFG -. configuration .-> FE
```



## 6. Local Development Reference

### 6.1 Service Endpoints

The following table lists the local application ports and the corresponding service endpoints.

| Application | Port | Local endpoint | Purpose |
|---|---:|---|---|
| Eureka Discovery Server | 8010 | http://localhost:8010 | Service registry and Eureka dashboard |
| Config Server | 8012 | http://localhost:8012/identity-service/default | Identity Service configuration |
| Identity Service | 8080 | http://localhost:8080/health | Service health endpoint |
| Customer Service | 8081 | http://localhost:8081/actuator/health | Service health endpoint |
| API Gateway | 8082 | http://localhost:8082/actuator/health | API entry point and health endpoint |
| Provider & Product Service | 8083 | http://localhost:8083/actuator/health | Service health endpoint |
| Investment Service | 8084 | http://localhost:8084/actuator/health | Service health endpoint |
| Payment Service | 8085 | http://localhost:8085/actuator/health | Service health endpoint |
| Insurance Service | 8086 | http://localhost:8086/actuator/health | Service health endpoint |
| Goal Service | 8087 | http://localhost:8087/actuator/health | Service health endpoint |
| Financial Engine Service | 8088 | http://localhost:8088/actuator/health | Service health endpoint |

### 6.2 API Documentation


Ensure that the required microservices are running and registered with Eureka before opening the centralized API documentation.

**Swagger UI:** http://localhost:8082/swagger-ui/index.html


| Service | Port | Swagger UI |
|---|---:|---|
| API Gateway | 8082 | http://localhost:8082/swagger-ui/index.html |
| Identity Service | 8080 | http://localhost:8080/swagger-ui/index.html |
| Customer Service | 8081 | http://localhost:8081/swagger-ui/index.html |
| Provider & Product Service | 8083 | http://localhost:8083/swagger-ui/index.html |
| Investment Service | 8084 | http://localhost:8084/swagger-ui/index.html |
| Payment Service | 8085 | http://localhost:8085/swagger-ui/index.html |

## 7. Application Workflows

## GOOGLE LOGIN


flowchart TD
A[Google OAuth callback] --> B[Validate Google identity]
B --> C[GoogleOAuthUserService]
C --> D{Google subject exists?}
D -->|Yes| E[Load existing user]
D -->|No| F{Email already exists?}
F -->|Yes| G[Reject automatic linking]
F -->|No| H[Create Google user]
E --> I[Generate one-time login code]
H --> I
I --> J[Angular exchanges code]
J --> K[Existing FinLongevity JWT]

<br>

### 7.1 User Registration and Authentication


```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Application
    participant GW as API Gateway
    participant ID as Identity Service
    participant DB as Identity Database

    User->>UI: Enter registration details
    UI->>GW: POST /api/identity/auth/register
    GW->>ID: Forward registration request
    ID->>ID: Validate request and encode password
    ID->>DB: Persist user account
    DB-->>ID: Saved user
    ID-->>UI: User response

    User->>UI: Enter login credentials
    UI->>GW: POST /api/identity/auth/login
    GW->>ID: Forward login request
    ID->>DB: Load user by login identifier
    DB-->>ID: User and encoded password
    ID->>ID: Verify password and generate JWT
    ID-->>UI: Authentication response with token
    UI->>UI: Retain token for authenticated requests
```
<br>

### 7.2 Authenticated API Request
```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Application
    participant GW as API Gateway
    participant S as Target Domain Service

    User->>UI: Open a protected screen or perform an action
    UI->>GW: HTTP request with Bearer JWT
    GW->>GW: Validate JWT and establish authenticated identity context
    GW->>S: Forward request to matching service
    S->>S: Apply service-level request handling and business rules
    S-->>GW: Domain response
    GW-->>UI: HTTP response
    UI-->>User: Render returned data or validation feedback
```

<br>

### 7.3 Customer Financial Profile Setup and Maintenance
```mermaid
flowchart TD
    A[User opens Profile] --> B{Profile already exists?}
    B -- No --> C[Display welcome / profile creation flow]
    C --> D[Enter profile information]
    B -- Yes --> E[Retrieve existing profile]
    E --> F[Display profile for review or editing]
    D --> G[Submit profile]
    F --> H[Submit profile changes]
    G --> I[Customer Service validates and persists profile]
    H --> I
    I --> J[Return saved profile]
    J --> K[Refresh profile view]
```

<br>

### 7.4 Customer-driven financial analysis

```mermaid
sequenceDiagram
    autonumber
    participant UI as Angular Financial Engine
    participant GW as API Gateway
    participant FE as Financial Engine
    participant CS as Customer Service
    participant IS as Investment Service
    participant DB as Financial Engine DB

    UI->>GW: POST /api/financial-engine/analyze/me?currency=INR
    GW->>GW: Validate JWT and add identity context
    GW->>FE: Forward authenticated request
    FE->>CS: Read profile, employment, income, assets, liabilities, expenses, risk and household
    CS-->>FE: Customer financial data
    FE->>FE: Normalize/assemble financial snapshot
    FE->>FE: Calculate cash flow, net worth, runway and longevity score
    FE->>DB: Persist completed analysis
    FE-->>UI: Analysis + customer-data mapping summary
```

<br><br>
```mermaid
flowchart TD
    A[Authenticated customer] --> B[Customer Service]
    B --> C[Maintain employment details]
    B --> D[Maintain income sources]
    B --> E[Maintain monthly expenses]
    B --> F[Maintain assets]
    B --> G[Maintain liabilities]
    B --> H[Maintain nominees and beneficiaries]
    B --> I[Maintain risk profile and investment preferences]
    B --> J[Maintain household and family members]
    F --> K[Calculate net worth]
    G --> K
    K --> L[Return financial position]
    C --> M[Persist customer financial records]
    D --> M
    E --> M
    F --> M
    G --> M
    H --> M
    I --> M
    J --> M
```

<br>

### 7.5 Provider and Product Discovery
```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Application
    participant GW as API Gateway
    participant PP as Provider & Product Service
    participant DB as Provider Database

    User->>UI: Open provider or product catalogue
    UI->>GW: Request providers or products
    GW->>PP: Route catalogue request
    PP->>DB: Query provider/product records
    DB-->>PP: Matching catalogue data
    PP-->>UI: Provider/product response through Gateway
    UI-->>User: Display catalogue information
```
<br>

### 7.6 Investment Management and Valuation
```mermaid
flowchart TD
    A[Customer opens Investments] --> B[Investment Service]
    B --> C[Retrieve customer's investment records]
    C --> D[Display investment portfolio]
    D --> E{User action}
    E -->|Create or update investment| F[Validate and persist investment]
    E -->|View transactions| G[Retrieve investment transaction history]
    E -->|View valuation| H[Retrieve valuation records]
    E -->|Record valuation| I[Validate and persist valuation evidence]
    F --> J[Return updated investment data]
    G --> K[Return transaction history]
    H --> L[Return valuation overview]
    I --> L
```
<br>

### 7.7 Payment Creation and Mock Processing
```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Application
    participant GW as API Gateway
    participant PAY as Payment Service
    participant DB as Payment Database

    User->>UI: Initiate a supported payment action
    UI->>GW: Submit payment request
    GW->>PAY: Route payment request
    PAY->>PAY: Validate request and business reference
    PAY->>DB: Persist payment in initial state
    DB-->>PAY: Payment record
    PAY-->>UI: Payment reference and current status

    User->>UI: Select mock payment outcome
    UI->>GW: POST /api/payments/{paymentId}/process-mock
    GW->>PAY: Forward mock processing request
    PAY->>PAY: Apply mock outcome and update payment status
    PAY->>DB: Persist updated payment and event history
    PAY-->>UI: Updated payment response
    UI-->>User: Display payment result
```
<br>

### 7.8 Goal Creation and Contribution
```mermaid
flowchart TD
    A[Customer opens Goals] --> B[Goal Service retrieves customer's goals]
    B --> C{Customer action}
    C -->|Create goal| D[Validate and save goal]
    D --> E[Add owner as goal member]
    C -->|View goal| F[Load goal details]
    C -->|Manage members| G[Validate access and add member]
    C -->|Contribute| H[Validate goal access and contribution]
    H --> I[Create pending contribution]
    I --> J[Request goal-contribution payment from Payment Service]
    J --> K[Return contribution/payment reference]
    E --> L[Return updated goal]
    F --> L
    G --> M[Return member information]
    K --> N[Display pending contribution]
```


<br>

### 7.9 Asynchronous Goal / Investment Payment Settlement Through Kafka

```mermaid
flowchart LR
    A[Investment payment request] --> B[Payment Service]
    B --> C[Payment state + event persistence]
    C --> D{Terminal outcome?}
    D -->|SUCCESS / FAILED| E[Publish PaymentStatusEvent]
    E --> F[Kafka topic: payment-status-events]
    F --> G[Investment Service consumer]
    G --> H[InvestmentPaymentSettlementService]
    H --> I[Update investment transaction / settlement state]
```
<br><br>

```mermaid
sequenceDiagram
    autonumber
    participant UI as Angular UI
    participant GW as API Gateway
    participant Goal as Goal Service
    participant GoalDB as Goal DB
    participant Pay as Payment Service
    participant PayDB as Payment DB
    participant Kafka as Kafka

    UI->>GW: POST /api/goals/{goalId}/contributions
    GW->>Goal: Forward authenticated request
    Goal->>GoalDB: Save PENDING contribution
    Goal->>Pay: Create GOAL_CONTRIBUTION payment
    Pay->>PayDB: Save payment + PAYMENT_CREATED event
    Pay-->>Goal: Payment ID
    Goal->>GoalDB: Store payment reference
    Goal-->>UI: Pending contribution + payment reference

    UI->>GW: POST /api/payments/{paymentId}/process-mock
    GW->>Pay: Process mock outcome
    Pay->>PayDB: Persist terminal status and payment event
    Pay->>Kafka: Publish PaymentStatusEvent after DB commit
    Kafka-->>Goal: payment-status-events
    Goal->>GoalDB: Reconcile contribution and goal progress
```
<br>


### 7.10 Insurance Application and Policy Management
```mermaid
flowchart TD
    A[Customer opens Insurance] --> B[Insurance Service]
    B --> C[Retrieve customer's applications and policies]
    C --> D[Display insurance information]
    D --> E{Customer or authorized workflow action}
    E -->|Create application| F[Validate and save application]
    E -->|Submit application| G[Apply submission transition]
    E -->|Record decision| H[Apply decision transition]
    E -->|View policies| I[Retrieve policy records]
    F --> J[Return application]
    G --> J
    H --> J
    I --> K[Return policy details]
```
<br>

### 7.11 Financial Analysis and Dashboard Generation
```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Application
    participant GW as API Gateway
    participant FE as Financial Engine
    participant CS as Customer Service
    participant IS as Investment Service
    participant DB as Financial Engine Database

    User->>UI: Request financial analysis
    UI->>GW: POST /api/financial-engine/analyze/me
    GW->>FE: Forward authenticated analysis request
    FE->>CS: Retrieve profile, income, expenses, assets and liabilities
    CS-->>FE: Customer financial data
    FE->>IS: Retrieve investment and valuation information
    IS-->>FE: Investment data and valuation evidence
    FE->>FE: Assemble financial inputs and calculate analysis metrics
    FE->>FE: Evaluate data quality and warnings
    FE->>DB: Persist analysis result
    DB-->>FE: Saved analysis
    FE-->>UI: Financial analysis response
    UI-->>User: Display financial dashboard
```
<br>

### 7.12 Retirement Planning Prefill
```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Application
    participant GW as API Gateway
    participant FE as Financial Engine
    participant CS as Customer Service
    participant IS as Investment Service

    User->>UI: Open retirement planning
    UI->>GW: GET /api/financial-engine/retirement/prefill/me
    GW->>FE: Forward request
    FE->>CS: Retrieve available customer financial and profile data
    CS-->>FE: Customer data
    FE->>IS: Retrieve investment information
    IS-->>FE: Investment information and valuation evidence
    FE->>FE: Assemble prefill values and identify missing or uncertain inputs
    FE-->>UI: Suggested retirement planning inputs and warnings
    UI-->>User: Populate planning form for review
```
<br>

### 7.13 Retirement Projection and Scenario Analysis
```mermaid
flowchart TD
    A[Customer selects a saved financial analysis] --> B[Provide retirement assumptions]
    B --> C[Financial Engine validates planning inputs]
    C --> D[Calculate accumulation and investment growth]
    C --> E[Model retirement expenses and inflation]
    C --> F[Model retirement income streams]
    D --> G[Estimate retirement corpus]
    E --> H[Project retirement-period cash flows]
    F --> H
    G --> I[Generate retirement projection]
    H --> I
    I --> J[Evaluate alternative assumptions / scenarios]
    J --> K[Persist projection results]
    K --> L[Return projection and scenario data]
    L --> M[Display projection charts and comparisons]
```
<br>

### 7.14 Debt Retirement Assessment
```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Application
    participant GW as API Gateway
    participant FE as Financial Engine
    participant CS as Customer Service

    User->>UI: Open debt-retirement assessment
    UI->>GW: GET /api/financial-engine/debt/retirement-assessment/me
    GW->>FE: Forward authenticated request
    FE->>CS: Retrieve customer liabilities and relevant financial inputs
    CS-->>FE: Debt and financial data
    FE->>FE: Assess repayment obligations and retirement impact
    FE-->>UI: Debt-retirement assessment
    UI-->>User: Display assessment and planning information
```
<br>

### 7.15 Retirement Planning and Debt Assessment Flow
Retirement planning is not a separate data-entry-only module. It uses the Financial Engine's customer and investment data collection to prefill planning inputs, then runs projection and assessment logic.

```mermaid
flowchart TD
    START(["Customer opens Financial Engine"]) --> PREFILL["Retirement Planning Prefill Controller"]
    PREFILL --> CUSTOMER["CustomerServiceClient"]
    PREFILL --> INVEST["InvestmentServiceClient"]
    CUSTOMER --> INPUTS["Profile, employment, income,<br/>expenses, assets, liabilities,<br/>risk profile and household"]
    INVEST --> PORTFOLIO["Investment holdings,<br/>transactions and valuation evidence"]
    INPUTS --> ASSEMBLE["Assemble retirement planning prefill"]
    PORTFOLIO --> ASSEMBLE
    ASSEMBLE --> USERINPUT["Customer reviews / supplies<br/>retirement assumptions"]
    USERINPUT --> PROJECTION["Retirement Projection Controller"]
    PROJECTION --> CALC["Retirement projection calculations"]
    CALC --> SCENARIOS["Scenario comparison"]
    SCENARIOS --> RESULT["Projection results for UI"]

    INPUTS --> DEBT["Debt Retirement Assessment Controller"]
    PORTFOLIO --> DEBT
    DEBT --> DEBTCALC["Debt retirement assessment"]
    DEBTCALC --> DEBTRESULT["Debt assessment result"]
```



## WEBSOCKETS

Angular
|
| HTTP WebSocket handshake + Bearer JWT
v
API Gateway
|
| Validates JWT
| Injects X-Authenticated-User-* headers
v
Customer Service
|
| GatewayAuthenticationFilter
| Creates GatewayUserPrincipal
v
WebSocket session
|
| Inherits authenticated Principal
v
STOMP messaging


### Flow: 

Angular application

Sends JWT in STOMP CONNECT headers


API Gateway

Allows only the WebSocket handshake path through without HTTP JWT validation


Customer Service

Validates JWT in a STOMP ChannelInterceptor


Authenticated WebSocket Principal

Sets the user identity and authorizes subsequent messages


## plan
WebSocket implementation plan
1. Gateway: WebSocket ticket issuance and validation.
2. Gateway: secure WebSocket handshake routing.
3. Customer Service: HandshakeInterceptor and authenticated Principal.
4. Customer Service: STOMP message authorization.
5. Conversation and message persistence.
6. Real-time chat delivery.
7. Angular integration.


## Gateway ticket validation:

sequenceDiagram
participant A as Angular
participant G as API Gateway
participant C as Customer Service
A->>G: Request ticket with JWT
G->>C: Forward authenticated request
C-->>A: Return one-time ticket
A->>G: WebSocket handshake with ticket
G->>G: Validate and consume ticket
G->>C: Forward trusted user identity
C-->>A: WebSocket connection established
