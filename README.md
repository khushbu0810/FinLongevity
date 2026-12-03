# FinLongevity

**A modular financial-wellness platform for managing customer financial profiles, investments, goals, payments, insurance workflows and financial-longevity projections.**

> **Repository snapshot:** Prepared from the source ZIP supplied on 29 November 2026. This README documents the implementation visible in that snapshot. It does not claim that every endpoint has been runtime-tested or that the application is production-ready.

## 1. Project Overview

FinLongevity is organized as a set of Spring Boot services with an Angular frontend. The API Gateway is the frontend's backend entry point. Business capabilities are separated into services, while the Financial Engine orchestrates data from other services for higher-level financial calculations.

### Core Functional Areas

- Identity registration, login, JWT authentication and Google OAuth 2.0 flow.
- Customer profile, employment, income, expenses, assets and liabilities.
- Household and family-member management, nominees and risk profile.
- Financial provider and product catalogue.
- Investment records, transactions and valuations.
- Payments and payment-event history.
- Financial goals, group goals, members and contributions.
- Insurance applications and policy-related workflows.
- Financial snapshots, health indicators, longevity scoring, retirement projections and debt-retirement assessment.
- Real-time direct and group chat with presence, typing indicators and message receipts.
### Backend Platform

The backend consists of 11 application services and a shared `core` module. The platform uses:

- **Spring Cloud Gateway** as the API entry point for the frontend.
- **Eureka Discovery Server** for service registration and discovery.
- **Spring Cloud Config Server** for centralized application configuration.
- **Apache Kafka** for asynchronous payment-status event communication.

## 2. Technology Stack

| Layer | Technology | Role in the application |
|---|---|---|
| Language | Java 21 | Backend implementation |
| Backend framework | Spring Boot | REST APIs, dependency injection, configuration and service modules |
| Microservices | Spring Cloud | Gateway, service discovery and centralized configuration |
| API Gateway | Spring Cloud Gateway | Routing, JWT validation, trusted identity propagation and rate limiting |
| Service discovery | Netflix Eureka | Service registration and discovery |
| Configuration | Spring Cloud Config | Centralized service configuration |
| Persistence | MySQL, Spring Data JPA, Hibernate | Relational persistence and ORM |
| Authentication | Spring Security, BCrypt, JWT/JJWT | Authentication, password hashing and token validation |
| OAuth | Google OAuth 2.0 / OIDC | Google identity login flow |
| Cache and ephemeral state | Redis | Application caches, rate limiting, one-time tickets/codes and chat presence |
| Event messaging | Apache Kafka, Spring Kafka | Payment-status event publishing and consumption |
| Resilience | Resilience4j | Circuit breaker and retry around selected Financial Engine clients |
| Real-time communication | WebSocket, STOMP, Spring Messaging | Chat messaging, inbox updates, typing, receipts and presence |
| API documentation | Springdoc OpenAPI / Swagger UI | API exploration and documentation |
| Operations | Spring Boot Actuator dependencies | Application health/operational endpoints where configured |
| Frontend | Angular, TypeScript, RxJS | Single-page application and user workflows |
| Frontend messaging | `@stomp/stompjs` | STOMP client over WebSocket |
| Local infrastructure | Docker Compose | Local Kafka and Redis infrastructure |
| Build tools | Maven, npm | Backend and frontend dependency/build management |

---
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
│   ├── provider-product-service/
│   └── ...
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

The backend is a Maven multi-module project. `core` contains shared types used across service boundaries, including the payment-status event contract. The Angular application is maintained separately under `finlongevity-ui`.

---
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
---

## --- Microservices and responsibilities

| Service/module | Responsibility |
|---|---|
| Eureka Discovery Server | Registers application services and provides service discovery. |
| Config Server | Provides centralized application configuration. |
| API Gateway | Routes frontend traffic, validates JWTs, propagates trusted identity headers and applies configured rate limits. |
| Identity Service | User registration, password login, JWT issuance, user details and Google OAuth login flow. |
| Customer Service | Customer profile and financial profile data, household/nominee/risk information, plus the chat backend. |
| Provider/Product Service | Financial provider and product catalogue management. |
| Investment Service | Investment records, transactions, valuations and payment settlement handling. |
| Payment Service | Payment creation and lifecycle, mock payment processing, event history and Kafka event publishing. |
| Goal Service | Financial goals, group goal membership, contributions, analytics and payment-status event handling. |
| Insurance Service | Insurance application and policy-related functionality. |
| Financial Engine Service | Financial snapshot assembly, financial-health analysis, longevity scoring, retirement projections, scenario simulation and debt-retirement assessment. |
| Core | Shared event and common backend contracts. |

---

## -- Communication patterns

| Communication | Pattern | Example |
|---|---|---|
| Angular to backend | HTTP REST | Profile, investment, payment and financial-engine APIs |
| Gateway to services | Routed HTTP | Gateway forwards requests to registered services |
| Financial Engine to Customer/Investment | Synchronous REST | Financial snapshot and retirement prefill data retrieval |
| Goal Service to Payment Service | Synchronous REST | Initiating a payment for a goal contribution |
| Payment Service to Goal/Investment | Asynchronous Kafka | Payment status event consumers update business state |
| Chat clients to Customer Service | WebSocket/STOMP | Persistent real-time conversation messaging |
| Redis-backed state | Redis operations | Caching, rate limiting, one-time tickets and online presence |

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

### -- Payment Kafka event flow

```mermaid
flowchart TD
    A[Payment Service] --> B[Persist payment and event]
    B --> C[Publish PaymentStatusEvent]
    C --> D[(Kafka topic: payment-status-events)]
    D --> E[Goal Service consumer]
    D --> F[Investment Service consumer]
    E --> G[Update goal contribution status]
    F --> H[Process investment payment settlement]
```

---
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



## 8. Real-time chat and collaboration

The chat system is implemented in Customer Service using Spring WebSocket/STOMP, MySQL persistence and Redis-backed temporary state/presence. The Angular client uses `@stomp/stompjs`.

### 8.1 Connection and authentication flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Angular Chat Client
    participant GW as API Gateway
    participant CS as Customer Service
    participant R as Redis
    participant WS as WebSocket/STOMP

    User->>UI: Open chat
    UI->>GW: Authenticated HTTP request for chat ticket
    GW->>CS: Forward trusted authenticated identity
    CS->>R: Store random ticket with short TTL
    CS-->>UI: Return one-time ticket
    UI->>GW: WebSocket upgrade with ticket
    GW->>R: Atomically consume ticket
    GW->>CS: Forward handshake with trusted identity headers
    CS->>CS: Handshake interceptor creates Principal
    CS-->>UI: WebSocket connection established
    UI->>WS: STOMP CONNECT / SUBSCRIBE
```

The ticket is short-lived (30 seconds) and single-use. The JWT is not placed in the WebSocket URL. The Gateway consumes the ticket and strips the ticket query parameter before forwarding the WebSocket handshake. The Customer Service handshake layer establishes an authenticated Principal from the trusted identity context.

### 8.2 Conversation functionality

| Feature | Implemented behavior |
|---|---|
| Direct conversations | Creates/reuses a direct conversation for a pair of identity users. A normalized pair key prevents direction-dependent duplicates. |
| Group conversations | Creates groups with a title and member list. The creator is assigned ADMIN. |
| Group membership | Adds members, removes members and allows members to leave. |
| Group administration | Supports rename, promote-to-admin and demote-to-member operations with last-admin protection. |
| Member listing | Returns active members with display name, role, online status and join time. |
| Conversation list | Returns direct/group conversation metadata, latest message preview, last activity and unread count. |

### 8.3 Messaging functionality

| Feature | Implementation |
|---|---|
| Persistent message send | STOMP application message is validated and persisted as a chat message. |
| Real-time broadcast | Message is broadcast to `/topic/conversations/{conversationId}`. |
| Message history | REST endpoint returns paginated conversation history. |
| Message editing | Sender can edit their own non-deleted message. |
| Soft deletion | Sender can soft-delete their own message; history retains a deleted representation. |
| Message types | Model defines `TEXT`, `IMAGE` and `FILE`. The enum does not alone prove a complete attachment upload/storage workflow. |
| Typing indicators | Client publishes typing events; server validates active membership and broadcasts to the conversation typing topic. |
| Sender identity | Sender identity is taken from the authenticated WebSocket Principal rather than trusted from the message body. |

### 8.4 Delivery and read receipts

- A receipt record is created for active conversation participants other than the sender.
- Clients can report message delivery.
- Clients can report conversation read state.
- `deliveredAt` and `readAt` timestamps are persisted.
- Receipt changes are broadcast on the conversation receipt topic.
- Unread counts are derived from unread receipt records.

### 8.5 Inbox notifications

When a new message is sent, the server generates private inbox events for recipients using `/user/queue/chat/inbox`. The Angular conversation list updates the latest message preview, timestamp and unread count, then sorts conversations by recent activity.

### 8.6 Online/offline presence

- Spring session-connected and session-disconnected events update Redis session tracking.
- Multiple sessions for the same user are supported.
- Online state changes when the first session connects; offline state changes when the last session disconnects.
- Redis Lua scripts make session set updates/counting atomic.
- Private presence events are delivered through `/user/queue/chat/presence`.

### 8.7 Subscription authorization

A STOMP channel interceptor validates conversation subscriptions. It checks the authenticated Principal and verifies that the user is an active participant before allowing subscription to protected conversation destinations. This is important because authenticating the WebSocket connection alone does not automatically authorize every topic subscription.


---

*Last updated: December 2026 *
