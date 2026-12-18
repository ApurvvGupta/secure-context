# Secure Context

A secure, role-based context retrieval system for AI-powered business queries. 
The system enforces data access permissions at the database level before 
providing relevant context to the inference layer.

## Features

- JWT-based authentication and role-based access control
- PostgreSQL Row-Level Security (RLS)
- Permission-aware context retrieval
- Sensitive data masking and prompt injection filtering
- AES-256-GCM encrypted conversation history
- User-specific rate limiting and automatic history expiry
- Deterministic financial and operational calculations
- Web-based chat interface with optional local LLM integration

## Architecture

```mermaid
flowchart TD
    A[Chat Interface] --> B[Authentication and Authorization]
    B --> C[Role-Specific Database Connection]
    C --> D[PostgreSQL RLS]
    D --> E[Secure Context Retrieval]
    E --> F[Context Sanitization]
    F --> G[Inference / Calculation]
    G --> H[Response Masking]
    H --> I[Encrypted History]
    H --> J[Response]
```

## Tech Stack

- **Backend:** Java 21, Spring Boot, Spring Security
- **Database:** PostgreSQL
- **Frontend:** HTML, CSS, JavaScript
- **Security:** JWT, BCrypt, AES-256-GCM
- **Inference:** Deterministic mock, optional Ollama integration
- **Testing:** JUnit, Postman
- **Build Tool:** Maven

## Getting Started

### Prerequisites

- Java 21
- Maven 3.9+
- PostgreSQL 18
- Windows PowerShell for the demo script

```powershell
git clone https://github.com/ApurvvGupta/secure-context.git
cd secure-context

$pgBin = Split-Path -Parent (Get-Command initdb.exe).Source
$repo = Join-Path $HOME '.m2\repository'

powershell.exe -NoProfile -File .\scripts\test-local.ps1 -PgBin $pgBin -Repo $repo -Demo
```

Ensure PostgreSQL binaries are available on PATH.

Open `http://localhost:8080` and sign in using the temporary credentials
configured during demo initialization.

## Example Queries

| Role | Query | Expected Result |
|---|---|---|
| Sales | November revenue growth YoY | 25% |
| Support | YoY change in pending tickets | -16% |
| Admin | Calculate operating margin | 52% |
| Sales | Calculate operating margin | Insufficient accessible data |

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/login` | Authenticate user |
| POST | `/api/chat` | Submit a query |
| GET | `/api/history` | Retrieve conversation history |

Protected endpoints require a valid JWT bearer token.

## Testing

The recorded verification includes 25 passing tests covering authentication,
database isolation, context sanitization, encryption, rate limiting and 
calculations, along with packaged HTTP verification.
