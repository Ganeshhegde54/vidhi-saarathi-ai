# Vidhi Saarathi AI — Spring Boot Backend (Java)

This project replaces the Node/Express `server.js` with a Spring Boot backend **without changing your frontend**.
It preserves the same endpoints so your existing HTML pages work unchanged.

## Endpoints
- `GET /health` — health check
- `GET /api/quota` — key usage statistics (in-memory)
- `POST /api/analyze` — body: `{ "prompt": "..." }` → calls Gemini with multi-key/model fallback

## Static Frontend
Spring serves files from `src/main/resources/static`:
- `index.html`, `auth.html`, `dashboard.html`, `results.html` (copied as-is from your upload)

Open `http://localhost:3000/index.html` after starting the app.

## Configure API Keys
Set environment variables (recommended) or put them in `application.properties`:
```
GEMINI_API_KEY_1=your_key_1
GEMINI_API_KEY_2=your_key_2
GEMINI_API_KEY_3=your_key_3
```

## Build & Run
Requirements: Java 22+, Maven 3.9+

```bash
mvn -v          # ensure Maven is installed
mvn spring-boot:run
# or: mvn clean package && java -jar target/saarathi-1.0.0.jar
```

The app listens on port **3000** to match your Node server.
