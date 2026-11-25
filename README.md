# credit-score

A Spring AI–powered credit brokerage assistant. The virtual advisor **Marie** welcomes clients, retrieves their credit score via a tool call, and recommends the most suitable credit product (mortgage, consumer loan, auto loan, personal loan, or debt consolidation) based on their profile.

## Prerequisites

| Tool | Version |
|------|---------|
| Java | 21+ |
| Maven | 3.9+ |
| jq *(for CLI testing)* | any |

## Environment variables

| Variable | Description |
|----------|-------------|
| `LLM_KEY` | API key for the LLM provider |
| `LLM_BASE_PATH` | Base URL of the LLM provider endpoint |

## Running the application

### IntelliJ IDEA

1. Go to **Run → Edit Configurations…**
2. Click **+** and choose **Application**
3. Set **Main class** to `com.creditscore.CreditScoreApplication`
4. In **Program arguments**, add:
   ```
   --spring.profiles.active=dev
   ```
5. In **Environment variables**, add:
   ```
   LLM_KEY=abcdef;LLM_BASE_PATH=https://my_server_url
   ```
6. Click **Apply** and **Run**

### CLI

The server starts on `http://localhost:8080`.

## Testing the conversation endpoint

The script `test-llm.sh` wraps the `POST /api/conversations` endpoint.

```
./test-llm.sh "<prompt>" [conversationId]
```

| Argument | Required | Description |
|----------|----------|-------------|
| `<prompt>` | yes | The message to send to the assistant |
| `conversationId` | yes | Numeric or string ID that groups messages into one conversation |

### Examples

**Start a new conversation** with a chosen ID:
```bash
./test-llm.sh "Bonjour, je voudrais un crédit immobilier" 17655562
```

**Continue the same conversation** (the assistant remembers the previous messages):
```bash
./test-llm.sh "Mon prénom est Alice" 17655562
./test-llm.sh "Quel crédit me recommandez-vous ?" 17655562
```

The endpoint returns JSON:
```json
{ "content": "Bonjour Alice ! Je suis Marie, votre conseillère..." }
```

## API reference

| Method | Path | Content-Type | Query param | Body |
|--------|------|-------------|-------------|------|
| `POST` | `/api/conversations` | `text/plain` | `conversationId` *(required)* | Plain-text message |

### Swagger UI

Once the application is running, the interactive API documentation is available at:

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI spec (JSON):** http://localhost:8080/v3/api-docs
