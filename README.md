# credit-score
Project that checks a person's debt or other credit data that is useful when deciding if a person could/couldn't subscribe to a credit 

## IntelliJ Run Configuration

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

## Running the application in CLI

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
